package com.cangshu.generator.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 代码生成配置（application.yml 中 gen.* 节点）。
 */
@Component
@ConfigurationProperties(prefix = "gen")
public class GenConfig {

    /** 生成作者 */
    @Getter
    private static String author = "cangshu";

    /** 生成包路径 */
    @Getter
    private static String packageName = "com.cangshu.business";

    /** 是否自动去除表前缀 */
    @Getter
    private static boolean autoRemovePre = true;

    /** 表前缀 */
    @Getter
    private static String tablePrefix = "";

    public void setAuthor(String author) {
        GenConfig.author = author;
    }

    public void setPackageName(String packageName) {
        GenConfig.packageName = packageName;
    }

    public void setAutoRemovePre(boolean autoRemovePre) {
        GenConfig.autoRemovePre = autoRemovePre;
    }

    public void setTablePrefix(String tablePrefix) {
        GenConfig.tablePrefix = tablePrefix;
    }
}