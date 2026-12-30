package com.cangshu.ai.gateway.tool;

import dev.langchain4j.model.chat.request.json.JsonObjectSchema;

/**
 * 网关 agent 工具 SPI：以 LangChain4j 的 JsonObjectSchema 为参数 schema 单一来源。
 * 工具在引擎适配器的 tool_calls 循环中被执行，执行上下文经 {@link AiToolContext} 传递。
 */
public interface AgentTool {

    /** 工具名（模型可见，建议 snake_case） */
    String name();

    /** 工具描述（模型可见，说明何时调用、返回什么） */
    String description();

    /** 参数 JSON schema（模型可见） */
    JsonObjectSchema paramSchema();

    /**
     * 执行工具。
     *
     * @param argumentsJson 模型给出的参数（OpenAI 协议 JSON 字符串，可能为空串）
     * @param context       编排层在请求线程捕获的登录人上下文
     * @return 工具结果 JSON 字符串（回填给模型）
     */
    String execute(String argumentsJson, AiToolContext context);

    /** schema 转 JSON 字符串（客户端缓存指纹用，schema 变更需重建客户端） */
    default String toJsonSchema() {
        return com.cangshu.common.utils.JsonUtils.toJsonString(paramSchema());
    }
}
