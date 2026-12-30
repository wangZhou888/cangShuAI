package com.cangshu.ai.enums;

import lombok.Getter;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * AI 网关调用引擎枚举。
 * 引擎名常量定义在 {@link EngineNames}（编译期常量，供 @Component bean 名注解引用），
 * 与配置项 cangshu.ai.gateway.engine、请求体 engine 字段共用同一来源，
 * 新增引擎只需：实现 ChatEngine + 在 EngineNames 登记常量并以此作 bean 名注册 + 在此枚举登记。
 */
@Getter
public enum GatewayEngine {

    /** LangChain4j 网关引擎 */
    LANGCHAIN4J(EngineNames.LANGCHAIN4J, "LangChain4j 引擎");

    private final String name;
    private final String desc;

    GatewayEngine(String name, String desc) {
        this.name = name;
        this.desc = desc;
    }

    /** 按名称解析引擎枚举（大小写不敏感），未识别返回 null */
    public static GatewayEngine of(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        for (GatewayEngine engine : values()) {
            if (engine.name.equalsIgnoreCase(name)) {
                return engine;
            }
        }
        return null;
    }

    /** 已登记引擎名清单（用于错误提示，随枚举自动扩展） */
    public static String registeredNames() {
        return Arrays.stream(values())
                .map(GatewayEngine::getName)
                .collect(Collectors.joining(" / "));
    }
}
