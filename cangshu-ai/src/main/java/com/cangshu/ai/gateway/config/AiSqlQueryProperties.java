package com.cangshu.ai.gateway.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 只读 SQL 查询工具（query_database / db_schema）配置（cangshu.ai.sql-query.*）。
 * <p>
 * 连接串默认跟随主数据源（application.yml 里用占位符引用 spring.datasource.*），
 * 但走的是独立物理连接与会话级 READ ONLY，绝不复用主连接池——主池的连接被改过会话状态会
 * 影响业务写入，而这里的会话只需要活到一条 SELECT 出结果。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "cangshu.ai.sql-query")
public class AiSqlQueryProperties {

    /** 是否下发只读查询工具（关闭后两个工具都不注册，模型看不到） */
    private boolean enabled = true;

    /** 只读连接串：建议指向只有 SELECT 权限的独立账号，把「不能写」落到 MySQL 权限层 */
    private String url;

    /** 只读账号 */
    private String username;

    /** 只读密码 */
    private String password;

    /**
     * 单次查询返回行数上限。SQL 没写 LIMIT 时自动补上；写了但超过本值时整条包一层
     * 派生表再截断（不直接改写模型写的 LIMIT，避免把它的排序语义改坏）。
     */
    private int maxRows = 200;

    /** 单条语句超时秒数：驱动侧 queryTimeout 与服务端 MAX_EXECUTION_TIME 双向兜底 */
    private int timeoutSeconds = 10;

    /** 回填给模型的结果 JSON 字符上限（结果会进上下文，后续每轮都重发，从紧） */
    private int maxChars = 6000;

    /** 同时执行的只读查询数上限（工具在模型回调线程里跑，超出的请求排队等待） */
    private int maxConcurrentQueries = 2;

    /** 排队等待秒数，超时回「查询繁忙」而不是让本轮回答一直挂着 */
    private int acquireTimeoutSeconds = 15;

    /**
     * 敏感列屏蔽：SQL 里出现任一列名（词边界匹配，字符串字面量不算）直接拒绝。
     * 全库可读的口径下，这是「口令与密钥不外泄」的唯一屏障，只能加不能减。
     */
    private List<String> blockedColumns = List.of(
            "password", "passwd", "pwd", "salt", "api_key", "apikey", "secret", "pepper",
            "private_key", "secret_key", "access_key", "token");

    /** 屏蔽库：系统库与元数据库不许出现在限定名里（mysql.user 存着口令散列） */
    private List<String> blockedSchemas = List.of(
            "mysql", "information_schema", "performance_schema", "sys");
}
