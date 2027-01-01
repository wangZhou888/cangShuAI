package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.config.AiSqlQueryProperties;
import com.cangshu.ai.gateway.tool.service.ReadOnlySqlExecutor;
import com.cangshu.ai.gateway.tool.service.SqlGuard;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * query_database 的入参侧行为：守门拒绝与参数问题都必须回成可操作的失败 JSON。
 * 按工具约定抛异常只会丢日志语义，所以这里验的是「不抛」与「说清楚怎么改」。
 * 真实取数与截断需要连库，不在单测范围内。
 */
class QueryDatabaseToolTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final AiToolContext CONTEXT =
            new AiToolContext(7L, "仓鼠", "127.0.0.1", "req-1", "conv-1");

    private QueryDatabaseTool tool;

    @BeforeEach
    void setUp() {
        AiSqlQueryProperties properties = new AiSqlQueryProperties();
        tool = new QueryDatabaseTool(new SqlGuard(properties), new ReadOnlySqlExecutor(properties), properties);
    }

    @Test
    void rejectsWriteStatementWithActionableMessage() {
        JsonNode out = JSON.readTree(tool.execute("{\"sql\":\"DELETE FROM sys_logininfor\"}", CONTEXT));
        assertFalse(out.path("success").asBoolean());
        assertTrue(out.path("message").asString("").contains("SELECT"));
    }

    @Test
    void rejectsSensitiveColumnBeforeTouchingDatabase() {
        JsonNode out = JSON.readTree(tool.execute(
                "{\"sql\":\"SELECT password FROM sys_user\"}", CONTEXT));
        assertFalse(out.path("success").asBoolean());
        assertTrue(out.path("message").asString("").contains("password"));
    }

    @Test
    void failsOnMissingArgumentsAndMalformedJson() {
        assertFalse(JSON.readTree(tool.execute("{}", CONTEXT)).path("success").asBoolean());
        assertFalse(JSON.readTree(tool.execute("", CONTEXT)).path("success").asBoolean());
        assertFalse(JSON.readTree(tool.execute("sql=select 1", CONTEXT)).path("success").asBoolean());
    }
}
