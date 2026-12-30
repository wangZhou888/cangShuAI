package com.cangshu.ai.gateway.engine;

import com.cangshu.common.exception.ServiceException;
import reactor.core.publisher.Flux;

/**
 * AI 调用引擎 SPI：网关对上层只暴露统一对话指令，
 * 具体由引擎实现（当前登记 langchain4j），保留 SPI 是为后续接入新引擎时编排层零改动。
 * 引擎标识用 @Component(EngineNames.LANGCHAIN4J) 的 bean 名表达，
 * 名称单一来源为 {@link com.cangshu.ai.enums.EngineNames}，网关按 bean 名注入路由。
 * <p>
 * 同步调用（chat）为引擎必备能力，委托给 SyncChatAdapter；
 * 流式调用（stream）为可选能力，支持流式的引擎覆写 supportsStreaming()
 * 并委托给 StreamChatAdapter，增量输出 EngineChatChunk，末尾 done chunk 携带 usage。
 */
public interface ChatEngine {

    /**
     * 发起一次同步对话调用。
     */
    EngineChatResult chat(EngineChatCommand command);

    /** 是否支持流式输出（默认不支持，双引擎均已覆写） */
    default boolean supportsStreaming() {
        return false;
    }

    /**
     * 发起一次流式对话调用：逐个增量发射文本，流末尾发射携带 token 用量的 done chunk。
     */
    default Flux<EngineChatChunk> stream(EngineChatCommand command) {
        throw new ServiceException("该引擎不支持流式调用");
    }
}
