package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.config.AiSqlQueryProperties;
import com.cangshu.ai.gateway.tool.service.ReadOnlySqlExecutor;
import com.cangshu.ai.gateway.tool.service.SqlGuard;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 只读数据库查询工具（Text2SQL 的落地端：SQL 由对话模型自己写，本工具负责守门与执行）。
 * <p>
 * 安全口径写死在三处，模型侧只是提示词：{@link SqlGuard} 挡掉写操作、加锁读、多语句、
 * 文件导出与敏感列，{@link ReadOnlySqlExecutor} 用会话级 READ ONLY + 语句超时 + 行数上限兜底，
 * 部署侧还可配一个只有 SELECT 权限的账号。所以即便模型被用户话术带偏，最多也只能读到
 * 屏蔽列之外的业务数据，改不了任何一行。
 * <p>
 * 列名一律由 {@code db_schema} 提供，不靠模型猜——猜错列名是这条链路最常见的失败原因。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "cangshu.ai.sql-query", name = "enabled", havingValue = "true", matchIfMissing = true)
public class QueryDatabaseTool implements AgentTool {

    private final SqlGuard sqlGuard;
    private final ReadOnlySqlExecutor executor;
    private final AiSqlQueryProperties properties;

    public QueryDatabaseTool(SqlGuard sqlGuard, ReadOnlySqlExecutor executor,
                             AiSqlQueryProperties properties) {
        this.sqlGuard = sqlGuard;
        this.executor = executor;
        this.properties = properties;
    }

    @Override
    public String name() {
        return "query_database";
    }

    @Override
    public String description() {
        return "只读查询业务数据库，用于统计与取数（典型场景：用户登录次数/登录成功失败/登录时间与活跃时段/"
                + "登录地点与设备分布/某用户最近一次登录）。你按 MySQL 8 语法自己写 SQL，本工具校验后执行。"
                + "硬约束：只能是一条 SELECT（或 WITH ... SELECT），不能有写操作、分号分隔的多条语句、注释、"
                + "INTO OUTFILE、FOR UPDATE/LOCK IN SHARE MODE 之类加锁读，也不能查口令与密钥类敏感列；"
                + "没写 LIMIT 会自动补上条数上限，要「前 N 条」请自己写 ORDER BY ... LIMIT N。"
                + "表的列名不确定时先调 db_schema，不要猜列名。"
                + "常用口径：sys_logininfor 是登录日志（user_name 登录账号、ipaddr 登录IP、login_location 登录地点、"
                + "browser 浏览器、os 操作系统、status 登录状态且 '0' 为成功 '1' 为失败、msg 提示信息、"
                + "login_time 登录时间）；按天聚合用 DATE_FORMAT(login_time, '%Y-%m-%d')，"
                + "近 N 天用 login_time >= DATE_SUB(CURDATE(), INTERVAL N DAY)；"
                + "要按部门/昵称统计可 JOIN sys_user（user_id、user_name、nick_name、dept_id）。"
                + "用户问的是「多少次/哪些天最多/最近一次」时，请在 SQL 里用 COUNT/SUM/MIN/MAX/GROUP BY 聚合，"
                + "不要把明细拉回来自己数。"
                + "返回 {\"success\":true,\"sql\":实际执行语句,\"rowCount\":n,\"truncated\":bool,\"rows\":[{列名:值}]}；"
                + "被拒或被 MySQL 报错时会返回 success:false 与可操作的中文原因，据此改写 SQL 再来一次；"
                + "rows 为空就如实说明没查到，绝不编造数字。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        return JsonObjectSchema.builder()
                .addStringProperty("sql", "一条 MySQL 8 的 SELECT 语句，例如 "
                        + "SELECT DATE_FORMAT(login_time, '%Y-%m-%d') AS day, COUNT(*) AS total, "
                        + "SUM(status = '0') AS success FROM sys_logininfor "
                        + "WHERE login_time >= DATE_SUB(CURDATE(), INTERVAL 7 DAY) GROUP BY day ORDER BY day")
                .required("sql")
                .build();
    }

    @Override
    public String execute(String argumentsJson, AiToolContext context) {
        JsonNode args;
        try {
            args = JsonUtils.getMapper().readTree(StringUtils.isBlank(argumentsJson) ? "{}" : argumentsJson);
        } catch (Exception e) {
            return JsonUtils.toJsonString(Map.of("success", false, "message", "参数不是合法 JSON，请重新调用"));
        }
        String sql = args.path("sql").asString(null);
        String executable;
        try {
            executable = sqlGuard.prepare(sql);
        } catch (SqlGuard.Reject e) {
            log.info("[AI工具] SQL 校验拒绝 userId={}, reason={}, sql={}",
                    context == null ? null : context.userId(), e.getMessage(), StringUtils.substring(sql, 0, 200));
            return JsonUtils.toJsonString(Map.of("success", false, "message", e.getMessage()));
        }

        long start = System.currentTimeMillis();
        ReadOnlySqlExecutor.Result result;
        try {
            result = executor.query(executable);
        } catch (Exception e) {
            log.warn("[AI工具] 只读查询失败 userId={}, sql={}, error={}",
                    context == null ? null : context.userId(), executable, e.getMessage());
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "SQL 执行失败：" + Objects.toString(e.getMessage(), e.getClass().getSimpleName())
                            + "；请据此改写语句，列名不确定先用 db_schema 查"));
        }

        Map<String, Object> payload = render(executable, result);
        log.info("[AI工具] 只读查询完成 userId={}, rows={}, truncated={}, cost={}ms, sql={}",
                context == null ? null : context.userId(), payload.get("rowCount"), payload.get("truncated"),
                System.currentTimeMillis() - start, StringUtils.substring(executable, 0, 200));
        return JsonUtils.toJsonString(payload);
    }

    /**
     * 结果 JSON 必须自带字符上限：它进了会话上下文，之后每轮都会重发给模型。
     * 超限时从尾部丢行（保留前面的行与聚合口径），而不是把 JSON 从中间截断成半截。
     */
    private Map<String, Object> render(String executable, ReadOnlySqlExecutor.Result result) {
        int maxChars = Math.max(500, properties.getMaxChars());
        List<Map<String, Object>> rows = new ArrayList<>(result.rows());
        boolean truncated = result.truncated();
        Map<String, Object> payload = new LinkedHashMap<>();
        String json;
        do {
            payload.clear();
            payload.put("success", true);
            payload.put("sql", executable);
            payload.put("rowCount", rows.size());
            payload.put("truncated", truncated);
            payload.put("rows", rows);
            json = JsonUtils.toJsonString(payload);
            if (json.length() <= maxChars || rows.size() <= 1) {
                break;
            }
            rows.remove(rows.size() - 1);
            truncated = true;
        } while (true);

        if (truncated) {
            payload.put("hint", "结果按条数或字符上限截断，需要更完整的结论请在 SQL 里加聚合或收窄时间范围");
        } else if (rows.isEmpty()) {
            payload.put("hint", "没有查到匹配数据，请如实告知用户，并检查时间范围与筛选条件是否过严");
        }
        return payload;
    }
}
