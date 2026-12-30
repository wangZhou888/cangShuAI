package com.cangshu.ai.enums;

/**
 * 引擎标识编译期常量：供 @Component bean 名注解与 GatewayEngine 枚举共同引用，
 * 保证引擎名在注解（要求常量表达式）与运行时校验之间只有一个来源。
 */
public interface EngineNames {

    /** LangChain4j 引擎 bean 名/配置值 */
    String LANGCHAIN4J = "langchain4j";
}
