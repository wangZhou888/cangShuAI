package com.cangshu.ai.gateway.engine.adapter;

import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.EngineChatChunk;
import reactor.core.publisher.Flux;

/**
 * 流式调用适配器 SPI：以 Flux 增量发射文本 chunk，
 * 流末尾发射携带 token 用量的 done chunk（LangChain4j 的
 * 回调式 API 与响应式流差异由适配器内部抹平）。
 */
public interface StreamChatAdapter {

    Flux<EngineChatChunk> stream(EngineChatCommand command);
}
