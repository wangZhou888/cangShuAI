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
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 库结构元数据工具：写 SQL 前给模型看「有哪些表、这张表有哪些列」。
 * <p>
 * 存在的理由是查库链路的头号失败原因不是权限而是猜列名——猜错一次就白烧一轮工具调用，
 * 用户看到的是「查不到」。有了它，{@code query_database} 的 SQL 才谈得上写得准。
 * <p>
 * 元数据查询由本工具自己发（表名走绑定参数），因此不受 {@code query_database} 那条
 * 「不许查 information_schema」的限制；但屏蔽列在这里同样不外泄：列清单直接过滤掉，
 * 模型看不到也就不会去查（比让它查了再被拒省一轮）。
 */
@Slf4j
@Component
@ConditionalOnProperty(prefix = "cangshu.ai.sql-query", name = "enabled", havingValue = "true", matchIfMissing = true)
public class DbSchemaTool implements AgentTool {

    private static final String TABLES_SQL = """
            SELECT table_name AS table_name, table_comment AS table_comment
            FROM information_schema.tables
            WHERE table_schema = DATABASE() AND table_type = 'BASE TABLE'
            ORDER BY table_name""";

    private static final String COLUMNS_SQL = """
            SELECT column_name AS column_name, column_type AS column_type,
                   column_key AS column_key, is_nullable AS nullable, column_comment AS column_comment
            FROM information_schema.columns
            WHERE table_schema = DATABASE() AND table_name = ?
            ORDER BY ordinal_position""";

    private final ReadOnlySqlExecutor executor;
    private final AiSqlQueryProperties properties;

    public DbSchemaTool(ReadOnlySqlExecutor executor, AiSqlQueryProperties properties) {
        this.executor = executor;
        this.properties = properties;
    }

    @Override
    public String name() {
        return "db_schema";
    }

    @Override
    public String description() {
        return "查当前库的表与列（只读元数据），用于写 query_database 的 SQL 之前确认表名和列名。"
                + "不传 table 返回全部表名与表注释；传 table 返回该表的列名、类型、键、能否为空与列注释"
                + "（口令、密钥一类敏感列不会出现在结果里）。"
                + "用户问登录次数、登录时间分布这类库里统计，而你对列名没有把握时先调本工具，别猜。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        return JsonObjectSchema.builder()
                .addStringProperty("table", "表名，例如 sys_logininfor；留空则只列全部表名。不要带库名前缀")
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
        String table = StringUtils.trimToEmpty(args.path("table").asString(null));
        try {
            return table.isEmpty() ? listTables(context) : describe(table, context);
        } catch (SqlGuard.Reject e) {
            return JsonUtils.toJsonString(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            log.warn("[AI工具] 库结构查询失败 table={}, error={}", table, e.getMessage());
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "库结构查询失败：" + Objects.toString(e.getMessage(), e.getClass().getSimpleName())));
        }
    }

    private String listTables(AiToolContext context) throws Exception {
        ReadOnlySqlExecutor.Result result = executor.query(TABLES_SQL);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("kind", "tables");
        payload.put("count", result.rows().size());
        payload.put("tables", result.rows());
        payload.put("hint", result.truncated()
                ? "表清单按上限截断，可直接把表名传给 table 参数看列"
                : "把要查的表名传给 table 参数即可拿到列名与列注释");
        log.info("[AI工具] 库表清单返回 userId={}, tables={}", context == null ? null : context.userId(),
                result.rows().size());
        return JsonUtils.toJsonString(payload);
    }

    private String describe(String rawTable, AiToolContext context) throws Exception {
        String table = SqlGuard.requireTableName(rawTable);
        ReadOnlySqlExecutor.Result result = executor.query(COLUMNS_SQL, table);
        List<String> blocked = properties.getBlockedColumns();
        List<Map<String, Object>> columns = new ArrayList<>();
        List<String> hidden = new ArrayList<>();
        for (Map<String, Object> row : result.rows()) {
            String name = Objects.toString(row.get("column_name"), "");
            if (blocked != null && blocked.contains(name.toLowerCase(Locale.ROOT))) {
                hidden.add(name);
                continue;
            }
            columns.add(row);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("kind", "columns");
        payload.put("table", table);
        payload.put("columnCount", columns.size());
        payload.put("columns", columns);
        if (!hidden.isEmpty()) {
            payload.put("hiddenColumns", hidden);
        }
        payload.put("hint", columns.isEmpty()
                ? "当前库里没有这张表，请先不传 table 看表清单"
                : "按这些列名写 SQL；status 之类的编码值含义看 column_comment，别自己定义");
        log.info("[AI工具] 表结构返回 userId={}, table={}, columns={}, hidden={}",
                context == null ? null : context.userId(), table, columns.size(), hidden.size());
        return JsonUtils.toJsonString(payload);
    }
}
