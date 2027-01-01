package com.cangshu.ai.gateway.tool.service;

import com.cangshu.ai.gateway.config.AiSqlQueryProperties;
import com.cangshu.common.utils.StringUtils;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 只读 SQL 守门：把「只能读、不能写、不能加锁」变成执行前的硬校验。
 * <p>
 * <b>校验文本与执行文本同源</b>是本类唯一的立足点：注释在这里被就地替换成单个空格后，
 * 送进数据库的就是这份去注释的语句，规则也全部跑在同一份（额外把字符串字面量内容置空、
 * 转小写的）文本上。只要两者同源同长度，「校验通过但执行的是另一回事」这类绕过就无从谈起
 * ——可执行注释 {@code /*! ... *}{@code /} 被替换掉之后自身失效，字面量里的 {@code 'delete from t'}
 * 也只是字符串。反引号标识符的内容刻意保留不置空，否则 {@code SELECT `password`} 会躲过敏感列检查。
 * <p>
 * 校验之外还有两层不依赖解析的兜底（见 {@link ReadOnlySqlExecutor}）：连接会话级 READ ONLY
 * 与服务端语句超时。MySQL 侧若再配一个只有 SELECT 权限的账号，就是三道锁。
 */
@Component
public class SqlGuard {

    /** 单条语句长度上限：统计类 SQL 远够不着，超限说明模型想把数据本身写进语句里 */
    private static final int MAX_SQL_CHARS = 4000;

    /** 允许的首关键字：一条纯读取语句 */
    private static final Pattern FIRST_WORD = Pattern.compile("^\\s*\\(?\\s*([a-z_]+)");

    /** 表名（db_schema 用）：不允许带库名前缀，交由元数据查询按当前库绑定参数 */
    private static final Pattern TABLE_NAME = Pattern.compile("^[A-Za-z_][A-Za-z0-9_$]{0,63}$");

    /** 限定名 schema.table 的形状（左段用来比对屏蔽库） */
    private static final Pattern QUALIFIED_NAME =
            Pattern.compile("([a-z_][a-z0-9_$]*)\\s*\\.\\s*[a-z_][a-z0-9_$]*");

    /**
     * 词法拒绝：一条 SELECT 里没有正当用途的关键字。
     * 只列「写与结构变更 / 加锁 / 导出 / 过程调用 / 拖垮连接的函数」，
     * 首关键字规则已经挡住了语句型写法，这里挡的是夹在读取语句里的尾巴
     * （{@code SELECT ... INTO OUTFILE}、{@code SELECT SLEEP(60)} 之类）。
     * 一律小写：扫描文本转过小写，大小写不一致会让规则静默失效。
     */
    private static final List<String> DENY_WORDS = List.of(
            "update", "delete", "merge", "create", "alter", "drop", "truncate", "rename",
            "grant", "revoke", "set", "commit", "rollback", "savepoint", "call", "execute",
            "prepare", "deallocate", "do", "handler", "kill", "shutdown", "load", "outfile",
            "dumpfile", "into", "use", "lock", "unlock", "share", "sleep", "benchmark",
            "load_file", "get_lock", "release_lock", "release_all_locks", "master_pos_wait");

    /** 加锁读的整句形态（FOR UPDATE / FOR SHARE / LOCK IN SHARE MODE 的残余部分） */
    private static final List<String> DENY_PHRASES = List.of("for update", "for share", "lock in share mode");

    private final AiSqlQueryProperties properties;

    public SqlGuard(AiSqlQueryProperties properties) {
        this.properties = properties;
    }

    /**
     * 把模型给的 SQL 变成可以安全执行的那一条：去注释、单语句、首关键字 SELECT/WITH、
     * 无敏感列与屏蔽库、条数封顶。
     *
     * @return 实际应送执行的语句（可能已自动补上或外层收紧 LIMIT）
     * @throws Reject 校验不通过，message 是给模型看的可操作中文说明
     */
    public String prepare(String rawSql) {
        if (StringUtils.isBlank(rawSql)) {
            throw new Reject("缺少参数 sql：要执行的 SELECT 语句不能为空");
        }
        String raw = rawSql.trim();
        if (raw.length() > MAX_SQL_CHARS) {
            throw new Reject("SQL 过长（" + raw.length() + " 字符，上限 " + MAX_SQL_CHARS
                    + "）：统计请用 COUNT/SUM/GROUP BY 在服务端聚合，不要把数据写进语句里");
        }
        if (raw.indexOf('\\') >= 0) {
            throw new Reject("SQL 里不要使用反斜杠转义（LIKE 通配请直接写字面字符）");
        }

        String executable = rewrite(raw, true);
        String scan = rewrite(raw, false).toLowerCase(Locale.ROOT);

        int semicolon = scan.indexOf(';');
        if (semicolon >= 0) {
            if (!scan.substring(semicolon + 1).isBlank()) {
                throw new Reject("一次只能执行一条语句（检测到分号分隔的多条语句）");
            }
            executable = executable.substring(0, semicolon).trim();
            scan = scan.substring(0, semicolon);
        }
        if (executable.isEmpty()) {
            throw new Reject("参数 sql 里没有可执行语句");
        }

        Matcher first = FIRST_WORD.matcher(scan);
        String firstWord = first.find() ? first.group(1).toUpperCase(Locale.ROOT) : "";
        if (!"SELECT".equals(firstWord) && !"WITH".equals(firstWord)) {
            throw new Reject("只允许执行一条 SELECT（或 WITH ... SELECT）查询语句，收到的是 "
                    + (firstWord.isEmpty() ? "无法识别的开头" : firstWord) + " 开头");
        }
        if (scan.indexOf('@') >= 0) {
            throw new Reject("不支持用户变量与系统变量（@、@@），请直接把条件写成字面量");
        }
        for (String phrase : DENY_PHRASES) {
            if (containsWord(scan, phrase)) {
                throw new Reject("不允许加锁读（FOR UPDATE / FOR SHARE / LOCK IN SHARE MODE）："
                        + "只读统计不需要锁，InnoDB 的普通 SELECT 本来就是快照读");
            }
        }
        for (String word : DENY_WORDS) {
            if (containsWord(scan, word)) {
                throw new Reject(denyMessage(word));
            }
        }
        rejectBlockedSchema(scan);
        rejectBlockedColumn(scan);
        return applyRowCap(executable, scan);
    }

    /** db_schema 用：表名先过形状校验，再交给带参数的元数据查询 */
    public static String requireTableName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (!TABLE_NAME.matcher(name).matches()) {
            throw new Reject("表名不合法：" + raw + "（只允许字母/数字/下划线，且不要带库名前缀）");
        }
        return name;
    }

    /**
     * 扫描文本与执行文本的共同来源：注释（{@code --}、{@code #}、{@code /* *}{@code /}）整段换成一个空格，
     * 用空格而不是空串是为了绝不把两个 token 粘成新关键字。
     *
     * @param keepLiterals true 得到可执行语句（字符串字面量原样保留），false 得到扫描文本（字面量内容置为空格）
     */
    static String rewrite(String sql, boolean keepLiterals) {
        StringBuilder out = new StringBuilder(sql.length());
        int i = 0;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (c == '\'' || c == '"') {
                i = copyLiteral(sql, i, c, keepLiterals, out);
                continue;
            }
            if (c == '`') {
                i = copyLiteral(sql, i, c, true, out);
                continue;
            }
            if ((c == '-' && sql.startsWith("--", i)) || c == '#') {
                while (i < n && sql.charAt(i) != '\n') {
                    i++;
                }
                out.append(' ');
                continue;
            }
            if (c == '/' && sql.startsWith("/*", i)) {
                int end = sql.indexOf("*/", i + 2);
                i = end < 0 ? n : end + 2;
                out.append(' ');
                continue;
            }
            out.append(c);
            i++;
        }
        return out.toString();
    }

    /**
     * 拷贝一段引号包裹的内容：字符串字面量按需把内容置为空格，反引号标识符始终原样保留。
     * 只认引号双写这一种转义（反斜杠转义在入口就被拒了），未闭合时到串尾。
     *
     * @return 结束引号之后的下标
     */
    private static int copyLiteral(String sql, int start, char quote, boolean keep, StringBuilder out) {
        out.append(quote);
        int i = start + 1;
        int n = sql.length();
        while (i < n) {
            char c = sql.charAt(i);
            if (c == quote) {
                if (i + 1 < n && sql.charAt(i + 1) == quote) {
                    out.append(keep ? quote : ' ').append(keep ? quote : ' ');
                    i += 2;
                    continue;
                }
                out.append(quote);
                return i + 1;
            }
            out.append(keep ? c : ' ');
            i++;
        }
        return n;
    }

    private void rejectBlockedSchema(String scan) {
        List<String> blocked = properties.getBlockedSchemas();
        if (blocked == null || blocked.isEmpty()) {
            return;
        }
        Matcher matcher = QUALIFIED_NAME.matcher(scan);
        while (matcher.find()) {
            String schema = matcher.group(1);
            if (blocked.contains(schema)) {
                throw new Reject("不允许查询 " + schema + " 库（系统库与元数据库不在只读查询范围内）");
            }
        }
    }

    private void rejectBlockedColumn(String scan) {
        List<String> blocked = properties.getBlockedColumns();
        if (blocked == null || blocked.isEmpty()) {
            return;
        }
        for (String column : blocked) {
            if (containsWord(scan, column.toLowerCase(Locale.ROOT))) {
                throw new Reject("列 " + column + " 属于敏感字段，不对外提供查询，请改查其他列");
            }
        }
    }

    /**
     * 条数封顶。没写 LIMIT 的直接补上；写了但超限的整条包一层派生表截断——
     * 不去改写模型自己写的 LIMIT 数字，因为 {@code ORDER BY x LIMIT 大值} 的排序语义只有
     * 保留在内层才成立，外层再加一个 LIMIT 取前 N 行正好是用户想要的「前 N」。
     */
    private String applyRowCap(String executable, String scan) {
        int maxRows = Math.min(1000, Math.max(1, properties.getMaxRows()));
        int limitAt = topLevelWord(scan, "limit");
        if (limitAt < 0) {
            return executable + " LIMIT " + maxRows;
        }
        Integer rows = limitRowCount(scan.substring(limitAt));
        if (rows != null && rows <= maxRows) {
            return executable;
        }
        return "SELECT * FROM (" + executable + ") ai_ro_cap LIMIT " + maxRows;
    }

    /** {@code LIMIT n} 与 {@code LIMIT off, n} 里的行数（后者取第二个数） */
    private static Integer limitRowCount(String limitTail) {
        Matcher matcher = Pattern.compile("^limit\\s+(\\d+)(\\s*,\\s*(\\d+))?").matcher(limitTail);
        if (!matcher.find()) {
            return null;
        }
        return matcher.group(3) == null
                ? Integer.parseInt(matcher.group(1)) : Integer.parseInt(matcher.group(3));
    }

    /** 括号深度为 0 处找关键字（子查询里的 LIMIT 不顶替外层的条数上限） */
    private static int topLevelWord(String scan, String word) {
        int depth = 0;
        for (int i = 0; i < scan.length(); i++) {
            char c = scan.charAt(i);
            if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (depth == 0 && scan.startsWith(word, i)
                    && !isWordChar(charAt(scan, i - 1))
                    && !isWordChar(charAt(scan, i + word.length()))) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsWord(String scan, String word) {
        int from = 0;
        while ((from = scan.indexOf(word, from)) >= 0) {
            if (!isWordChar(charAt(scan, from - 1)) && !isWordChar(charAt(scan, from + word.length()))) {
                return true;
            }
            from++;
        }
        return false;
    }

    /** {@code _} 必须算词字符，否则 update_time 会被判成 UPDATE、api_key_id 会被判成 api_key */
    private static boolean isWordChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '$';
    }

    private static char charAt(String text, int index) {
        return index < 0 || index >= text.length() ? '\0' : text.charAt(index);
    }

    private static String denyMessage(String word) {
        String shown = word.toUpperCase(Locale.ROOT);
        return switch (word) {
            case "into", "outfile", "dumpfile", "load" ->
                    "不允许导出文件或加载外部数据（INTO OUTFILE/DUMPFILE、LOAD DATA）";
            case "lock", "unlock", "share" ->
                    "不允许加锁或显式锁（FOR UPDATE / FOR SHARE / LOCK IN SHARE MODE）：只读统计用快照读就够了";
            case "sleep", "benchmark", "master_pos_wait", "get_lock", "release_lock",
                    "release_all_locks", "load_file" ->
                    "不允许调用 " + shown + "：它会长时间占连接或读写服务端文件";
            default -> "只读查询里不允许出现关键字 " + shown + "，请改写成纯 SELECT 统计语句";
        };
    }

    /** 校验不通过：message 原样回给模型照着改，与「SQL 语法/执行错误」区分开 */
    public static class Reject extends RuntimeException {
        public Reject(String message) {
            super(message);
        }
    }
}
