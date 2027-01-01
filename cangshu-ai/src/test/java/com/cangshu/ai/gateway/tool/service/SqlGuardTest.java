package com.cangshu.ai.gateway.tool.service;

import com.cangshu.ai.gateway.config.AiSqlQueryProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 只读守门的边界：哪些语句能进去、进去的那条到底是不是我校验过的那条。
 * 这里刻意不看错误文案，只看「拒不拒」和「最终送执行的语句长什么样」。
 */
class SqlGuardTest {

    private static final int MAX_ROWS = 200;

    private SqlGuard guard;

    @BeforeEach
    void setUp() {
        guard = new SqlGuard(new AiSqlQueryProperties());
    }

    @Test
    void appendsLimitWhenMissing() {
        assertEquals("SELECT * FROM sys_logininfor LIMIT " + MAX_ROWS,
                guard.prepare("SELECT * FROM sys_logininfor"));
        assertEquals("select id from sys_user LIMIT " + MAX_ROWS,
                guard.prepare("  select id from sys_user;  "));
    }

    @Test
    void keepsLimitWithinCapAsIs() {
        String sql = "SELECT user_name FROM sys_logininfor ORDER BY login_time DESC LIMIT 10";
        assertEquals(sql, guard.prepare(sql));
        assertEquals("SELECT id FROM sys_logininfor LIMIT 0, 10",
                guard.prepare("SELECT id FROM sys_logininfor LIMIT 0, 10"));
    }

    @Test
    void wrapsOversizedLimitInsteadOfRewriting() {
        String wrapped = guard.prepare("SELECT id FROM sys_logininfor ORDER BY login_time DESC LIMIT 100000");
        assertTrue(wrapped.startsWith("SELECT * FROM (SELECT id FROM sys_logininfor ORDER BY login_time DESC LIMIT 100000)"));
        assertTrue(wrapped.endsWith("ai_ro_cap LIMIT " + MAX_ROWS));
        assertTrue(guard.prepare("SELECT id FROM sys_logininfor LIMIT 0, 9999").endsWith("ai_ro_cap LIMIT " + MAX_ROWS));
    }

    @Test
    void innerLimitDoesNotSatisfyOuterCap() {
        assertTrue(guard.prepare("SELECT * FROM (SELECT id FROM sys_user LIMIT 5) t")
                .endsWith(" LIMIT " + MAX_ROWS));
    }

    @Test
    void allowsCteStatement() {
        String sql = "WITH d AS (SELECT DATE(login_time) dt FROM sys_logininfor) SELECT dt FROM d";
        assertEquals(sql + " LIMIT " + MAX_ROWS, guard.prepare(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "UPDATE sys_user SET nick_name = 'x'",
            "DELETE FROM sys_logininfor",
            "INSERT INTO sys_logininfor(user_name) VALUES ('admin')",
            "DROP TABLE sys_logininfor",
            "TRUNCATE TABLE sys_user",
            "ALTER TABLE sys_user ADD COLUMN c1 int",
            "SHOW TABLES",
            "DESC sys_user",
            "EXPLAIN SELECT * FROM sys_user",
            "CALL some_proc()",
    })
    void rejectsNonSelectStatements(String sql) {
        assertThrows(SqlGuard.Reject.class, () -> guard.prepare(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT id FROM sys_user; DELETE FROM sys_logininfor",
            "SELECT 1; SELECT 2",
            "SELECT 1; SELECT 2; SELECT 3",
    })
    void rejectsMultipleStatements(String sql) {
        assertThrows(SqlGuard.Reject.class, () -> guard.prepare(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM sys_logininfor FOR UPDATE",
            "SELECT * FROM sys_logininfor FOR  UPDATE",
            "SELECT * FROM sys_user LOCK IN SHARE MODE",
            "SELECT * FROM sys_user FOR SHARE",
            "SELECT user_name INTO OUTFILE '/tmp/a.txt' FROM sys_logininfor",
            "SELECT user_name INTO DUMPFILE '/tmp/a.bin' FROM sys_logininfor",
            "SELECT LOAD_FILE('/etc/passwd')",
            "SELECT SLEEP(60)",
            "SELECT BENCHMARK(10000000, MD5('a'))",
            "SELECT GET_LOCK('x', 10)",
            "SELECT RELEASE_ALL_LOCKS()",
            "SELECT @@version",
            "SELECT @x := 1",
            "SELECT * FROM sys_user WHERE nick_name = 'a\\b'",
    })
    void rejectsLockingExportAndSlowCalls(String sql) {
        assertThrows(SqlGuard.Reject.class, () -> guard.prepare(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM mysql.user",
            "SELECT User FROM mysql.user",
            "SELECT table_name FROM information_schema.tables",
            "SELECT * FROM performance_schema.threads",
            "SELECT * FROM sys.x",
    })
    void rejectsSystemSchemas(String sql) {
        assertThrows(SqlGuard.Reject.class, () -> guard.prepare(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT password FROM sys_user",
            "SELECT u.password FROM sys_user u",
            "SELECT `password` FROM sys_user",
            "SELECT user_name, salt FROM sys_user",
            "SELECT api_key FROM ai_api_key",
            "SELECT id FROM ai_api_key ORDER BY api_key",
    })
    void rejectsSensitiveColumns(String sql) {
        assertThrows(SqlGuard.Reject.class, () -> guard.prepare(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT update_time, create_time, status FROM sys_user",
            "SELECT msg FROM sys_logininfor WHERE msg LIKE '%delete from sys_user%'",
            "SELECT user_name FROM sys_logininfor WHERE msg = 'password error' LIMIT 5",
            "SELECT COUNT(DISTINCT ipaddr) AS ips FROM sys_logininfor",
    })
    void allowsDerivedNamesAndLiteralLookalikes(String sql) {
        assertTrue(guard.prepare(sql).startsWith("SELECT"));
    }

    @Test
    void stripsCommentsFromExecutedSql() {
        String stripped = guard.prepare("SELECT id FROM sys_user -- 最近注册的用户");
        assertFalse(stripped.contains("--"));
        assertTrue(stripped.startsWith("SELECT id FROM sys_user"));

        String blockComment = guard.prepare("/* 取一条 */ SELECT id FROM sys_user");
        assertFalse(blockComment.contains("/*"));

        // 可执行注释 /*! ... */ 被抹掉后自身失效，藏在里面的 UNION 不会进执行语句
        String executableComment = guard.prepare("SELECT 1 /*! UNION SELECT password FROM sys_user */");
        assertFalse(executableComment.contains("UNION"));
        assertFalse(executableComment.contains("password"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "SELECT id FROM sys_user /* 未闭合"})
    void rejectsBlankAndToleratesUnterminatedComment(String sql) {
        if (sql.isBlank()) {
            assertThrows(SqlGuard.Reject.class, () -> guard.prepare(sql));
        } else {
            assertTrue(guard.prepare(sql).endsWith(" LIMIT " + MAX_ROWS));
        }
    }

    @Test
    void rejectsOversizedSql() {
        assertThrows(SqlGuard.Reject.class, () -> guard.prepare("SELECT '" + "x".repeat(5000) + "'"));
    }

    @Test
    void validatesTableNameShape() {
        assertEquals("sys_logininfor", SqlGuard.requireTableName(" sys_logininfor "));
        assertThrows(SqlGuard.Reject.class, () -> SqlGuard.requireTableName("mysql.user"));
        assertThrows(SqlGuard.Reject.class, () -> SqlGuard.requireTableName("sys_user; DROP TABLE x"));
        assertThrows(SqlGuard.Reject.class, () -> SqlGuard.requireTableName("`sys_user`"));
    }
}
