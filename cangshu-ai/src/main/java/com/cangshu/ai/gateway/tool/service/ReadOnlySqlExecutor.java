package com.cangshu.ai.gateway.tool.service;

import com.cangshu.ai.gateway.config.AiSqlQueryProperties;
import com.cangshu.common.utils.StringUtils;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * 只读 SQL 执行器：每次查询独占一条物理连接，用完即弃，绝不碰主连接池。
 * <p>
 * 三条只读保障叠在一起用（任何一条单独都不够看）：
 * <ol>
 *     <li>{@code setReadOnly(true)} 加会话级 {@code SET SESSION TRANSACTION READ ONLY}——
 *     InnoDB 在该会话里直接拒绝写入与锁定读（报 1792），即使 {@link SqlGuard} 的词法校验漏了什么也写不进去；</li>
 *     <li>{@code MAX_EXECUTION_TIME} + 驱动侧 {@code queryTimeout}，双向兜住 {@code SLEEP} 类慢查询；</li>
 *     <li>{@code setMaxRows(maxRows+1)} 让服务端提前收尾，多取的那 1 行只用来判断「是否还有后续数据」。
 *     并发由信号量限死，避免模型连查时把库打满。</li>
 * </ol>
 * 不复用主 {@code DataSource} 是刻意的：主池连接被改过会话状态会回给业务请求，
 * 而本类的会话只活到一条 SELECT 出结果，脏了也只是丢掉。
 */
@Component
public class ReadOnlySqlExecutor {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AiSqlQueryProperties properties;
    private final Semaphore permits;

    public ReadOnlySqlExecutor(AiSqlQueryProperties properties) {
        this.properties = properties;
        this.permits = new Semaphore(Math.max(1, properties.getMaxConcurrentQueries()), true);
    }

    /**
     * 执行一条只读查询。
     *
     * @param sql 已定稿的语句（模型写的走 {@link SqlGuard#prepare} 校验过，工具自己的元数据查询直接进来）
     * @return 行列表与「是否被条数上限截断」
     * @throws SQLException 连接失败、超时、语法错误、被服务端只读拒绝
     */
    public Result query(String sql) throws SQLException {
        return query(sql, new Object[0]);
    }

    /**
     * 带参数的只读查询：工具自己的元数据查询走这里，把外部给的表名留在绑定参数里，
     * 不拼进语句。
     */
    public Result query(String sql, Object... params) throws SQLException {
        int maxRows = Math.min(1000, Math.max(1, properties.getMaxRows()));
        boolean acquired;
        try {
            acquired = permits.tryAcquire(Math.max(1, properties.getAcquireTimeoutSeconds()), TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SQLException("等待只读查询配额时被中断");
        }
        if (!acquired) {
            throw new SQLException("只读查询并发已满（上限 " + properties.getMaxConcurrentQueries()
                    + "），请改用聚合条件后重试");
        }
        try (Connection conn = openReadOnlyConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) {
                stmt.setObject(i + 1, params[i]);
            }
            stmt.setQueryTimeout(Math.max(1, properties.getTimeoutSeconds()));
            // 多取 1 行只为判断截断，真正的行数上限在下面的读取循环里
            stmt.setMaxRows(maxRows + 1);
            try (ResultSet rs = stmt.executeQuery()) {
                return readRows(rs, maxRows);
            }
        } finally {
            permits.release();
        }
    }

    /** 独立只读连接：会话级 READ ONLY + 服务端语句超时，连接本身不进任何池 */
    private Connection openReadOnlyConnection() throws SQLException {
        if (StringUtils.isBlank(properties.getUrl())) {
            throw new IllegalStateException("未配置 cangshu.ai.sql-query.url，只读查询不可用");
        }
        Connection conn = DriverManager.getConnection(properties.getUrl(),
                properties.getUsername(), properties.getPassword());
        try {
            conn.setReadOnly(true);
            int timeoutMillis = Math.max(1, properties.getTimeoutSeconds()) * 1000;
            try (Statement init = conn.createStatement()) {
                init.execute("SET SESSION TRANSACTION READ ONLY");
                init.execute("SET SESSION MAX_EXECUTION_TIME = " + timeoutMillis);
            }
        } catch (SQLException | RuntimeException e) {
            conn.close();
            throw e;
        }
        return conn;
    }

    private Result readRows(ResultSet rs, int maxRows) throws SQLException {
        ResultSetMetaData meta = rs.getMetaData();
        int columns = meta.getColumnCount();
        List<Map<String, Object>> rows = new ArrayList<>();
        boolean truncated = false;
        while (rs.next()) {
            if (rows.size() >= maxRows) {
                truncated = true;
                break;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            for (int i = 1; i <= columns; i++) {
                row.put(uniqueLabel(row, meta.getColumnLabel(i), i), display(rs.getObject(i)));
            }
            rows.add(row);
        }
        return new Result(rows, truncated);
    }

    /** 同名列（select a, b as a）不能互相覆盖，第二个起带上下标 */
    private static String uniqueLabel(Map<String, Object> row, String label, int index) {
        String name = StringUtils.isBlank(label) ? "column_" + index : label;
        return row.containsKey(name) ? name + "_" + index : name;
    }

    /**
     * 值到「模型读得懂的 JSON 值」的收敛：时间一律成 {@code yyyy-MM-dd HH:mm:ss} 字符串
     * （避免驱动返回 Timestamp 还是 LocalDateTime 的口径差异写进上下文），二进制只报长度。
     */
    private static Object display(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof java.sql.Timestamp timestamp) {
            return DATE_TIME.format(timestamp.toLocalDateTime());
        }
        if (value instanceof java.sql.Date date) {
            return date.toLocalDate().toString();
        }
        if (value instanceof java.sql.Time time) {
            return time.toLocalTime().toString();
        }
        if (value instanceof LocalDateTime dateTime) {
            return DATE_TIME.format(dateTime);
        }
        if (value instanceof LocalDate date) {
            return date.toString();
        }
        if (value instanceof byte[] bytes) {
            return "[binary " + bytes.length + " bytes]";
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value;
        }
        return String.valueOf(value);
    }

    /**
     * @param rows      结果行（列名 → 值，保持 select 顺序）
     * @param truncated 是否因为条数上限而截断（配置上限与服务端返回都可能触发）
     */
    public record Result(List<Map<String, Object>> rows, boolean truncated) {
    }
}
