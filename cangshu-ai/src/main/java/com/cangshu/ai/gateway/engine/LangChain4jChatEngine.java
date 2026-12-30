package com.cangshu.ai.gateway.engine;

import com.cangshu.ai.enums.AiModelType;
import com.cangshu.ai.gateway.engine.adapter.lc4j.LangChain4jImageChatAdapter;
import com.cangshu.ai.gateway.engine.adapter.lc4j.LangChain4jStreamChatAdapter;
import com.cangshu.ai.gateway.engine.adapter.lc4j.LangChain4jSyncChatAdapter;
import com.cangshu.ai.enums.EngineNames;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * LangChain4j 引擎（bean 名 langchain4j）：薄分派层，
 * 同步/流式分别委托 LangChain4jSyncChatAdapter / LangChain4jStreamChatAdapter，
 * 基于 langchain4j-open-ai（OpenAI 兼容协议，boot4 starter 引入），
 * baseUrl/密钥/模型编码均来自库表数据而非 starter 的静态属性自动配置。
 */
@Component(EngineNames.LANGCHAIN4J)
public class LangChain4jChatEngine implements ChatEngine {

    private final LangChain4jSyncChatAdapter syncAdapter;
    private final LangChain4jStreamChatAdapter streamAdapter;
    private final LangChain4jImageChatAdapter imageAdapter;

    public LangChain4jChatEngine(LangChain4jSyncChatAdapter syncAdapter, LangChain4jStreamChatAdapter streamAdapter,
                                LangChain4jImageChatAdapter imageAdapter) {
        this.syncAdapter = syncAdapter;
        this.streamAdapter = streamAdapter;
        this.imageAdapter = imageAdapter;
    }

    @Override
    public EngineChatResult chat(EngineChatCommand command) {
        return AiModelType.IMAGE.getCode().equalsIgnoreCase(command.modelType())
                ? imageAdapter.chat(command) : syncAdapter.chat(command);
    }

    @Override
    public boolean supportsStreaming() {
        return true;
    }

    @Override
    public Flux<EngineChatChunk> stream(EngineChatCommand command) {
        return AiModelType.IMAGE.getCode().equalsIgnoreCase(command.modelType())
                ? imageAdapter.stream(command) : streamAdapter.stream(command);
    }
}
