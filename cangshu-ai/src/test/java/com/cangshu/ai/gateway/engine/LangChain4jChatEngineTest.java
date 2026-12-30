package com.cangshu.ai.gateway.engine;

import com.cangshu.ai.gateway.engine.adapter.lc4j.LangChain4jImageChatAdapter;
import com.cangshu.ai.gateway.engine.adapter.lc4j.LangChain4jStreamChatAdapter;
import com.cangshu.ai.gateway.engine.adapter.lc4j.LangChain4jSyncChatAdapter;
import dev.langchain4j.data.message.UserMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import reactor.core.publisher.Flux;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LangChain4jChatEngineTest {

    private final LangChain4jSyncChatAdapter syncAdapter = mock(LangChain4jSyncChatAdapter.class);
    private final LangChain4jStreamChatAdapter streamAdapter = mock(LangChain4jStreamChatAdapter.class);
    private final LangChain4jImageChatAdapter imageAdapter = mock(LangChain4jImageChatAdapter.class);
    private final LangChain4jChatEngine engine = new LangChain4jChatEngine(syncAdapter, streamAdapter, imageAdapter);

    @ParameterizedTest
    @ValueSource(strings = {"image", "IMAGE", "ImAgE"})
    void routesImageChatOnlyToImageAdapter(String modelType) {
        EngineChatCommand command = command(modelType);
        EngineChatResult expected = new EngineChatResult("![image](</profile/generated/test.png>)", null, 7, 11, 18);
        when(imageAdapter.chat(command)).thenReturn(expected);

        assertSame(expected, engine.chat(command));

        verify(imageAdapter).chat(same(command));
        verifyNoMoreInteractions(imageAdapter);
        verifyNoInteractions(syncAdapter, streamAdapter);
    }

    @ParameterizedTest
    @ValueSource(strings = {"image", "IMAGE", "ImAgE"})
    void routesImageStreamOnlyToImageAdapter(String modelType) {
        EngineChatCommand command = command(modelType);
        Flux<EngineChatChunk> expected = Flux.just(
                EngineChatChunk.delta("![image](</profile/generated/test.png>)"), EngineChatChunk.done(7, 11, 18));
        when(imageAdapter.stream(command)).thenReturn(expected);

        assertSame(expected, engine.stream(command));

        verify(imageAdapter).stream(same(command));
        verifyNoMoreInteractions(imageAdapter);
        verifyNoInteractions(syncAdapter, streamAdapter);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"chat", "CHAT", "completion", "reasoning", "multimodal", "", "unknown"})
    void routesNonImageChatOnlyToExistingSyncAdapter(String modelType) {
        EngineChatCommand command = command(modelType);
        EngineChatResult expected = new EngineChatResult("ordinary answer", null, 2, 3, 5);
        when(syncAdapter.chat(command)).thenReturn(expected);

        assertSame(expected, engine.chat(command));

        verify(syncAdapter).chat(same(command));
        verifyNoMoreInteractions(syncAdapter);
        verifyNoInteractions(imageAdapter, streamAdapter);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"chat", "CHAT", "completion", "reasoning", "multimodal", "", "unknown"})
    void routesNonImageStreamOnlyToExistingStreamAdapter(String modelType) {
        EngineChatCommand command = command(modelType);
        Flux<EngineChatChunk> expected = Flux.just(
                EngineChatChunk.delta("ordinary answer"), EngineChatChunk.done(2, 3, 5));
        when(streamAdapter.stream(command)).thenReturn(expected);

        assertSame(expected, engine.stream(command));

        verify(streamAdapter).stream(same(command));
        verifyNoMoreInteractions(streamAdapter);
        verifyNoInteractions(imageAdapter, syncAdapter);
    }

    @Test
    void stillAdvertisesStreamingSupport() {
        assertTrue(engine.supportsStreaming());
        verifyNoInteractions(syncAdapter, streamAdapter, imageAdapter);
    }

    private EngineChatCommand command(String modelType) {
        return new EngineChatCommand("http://127.0.0.1:1/v1", "unused-key", "test-model", "route-request-1",
                List.of(UserMessage.from("hello")), 0.7, 256, null, 30, List.of(), null, modelType, "test-vendor");
    }
}
