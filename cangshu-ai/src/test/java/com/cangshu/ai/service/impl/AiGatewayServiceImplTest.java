package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.ai.domain.AiCallLog;
import com.cangshu.ai.domain.AiModel;
import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.enums.AiStatus;
import com.cangshu.ai.enums.CallLogStatus;
import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.dto.GatewayChatEvent;
import com.cangshu.ai.gateway.dto.GatewayChatRequest;
import com.cangshu.ai.gateway.engine.ChatEngine;
import com.cangshu.ai.gateway.engine.EngineChatChunk;
import com.cangshu.ai.gateway.engine.EngineChatResult;
import com.cangshu.ai.gateway.memory.ChatMemoryService;
import com.cangshu.ai.gateway.route.ApiKeyRouter;
import com.cangshu.ai.gateway.route.KeyCircuitBreaker;
import com.cangshu.ai.mapper.AiCallLogMapper;
import com.cangshu.ai.service.AiApiKeyService;
import com.cangshu.ai.service.AiModelService;
import com.cangshu.ai.service.AiVendorService;
import com.cangshu.common.core.domain.model.LoginUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AiGatewayServiceImplTest {

    private final AiGatewayServiceImpl service = new AiGatewayServiceImpl();
    private final ChatEngine engine = mock(ChatEngine.class);
    private final AiCallLogMapper logs = mock(AiCallLogMapper.class);
    private final ChatMemoryService memory = mock(ChatMemoryService.class);
    private final ApiKeyRouter router = mock(ApiKeyRouter.class);
    private final KeyCircuitBreaker breaker = spy(new KeyCircuitBreaker());
    private final AiApiKeyService keys = mock(AiApiKeyService.class);
    private final GatewayChatRequest request = new GatewayChatRequest();

    @BeforeEach
    void setUp() {
        LoginUser user = new LoginUser();
        user.setUserId(7L);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, List.of()));

        AiGatewayProperties properties = new AiGatewayProperties();
        properties.getTools().setEnabled(false);
        AiModel model = new AiModel();
        model.setId(1L);
        model.setVendorId(2L);
        model.setModelType("chat");
        model.setModelCode("test-model");
        model.setStatus(AiStatus.ENABLED.getCode());
        AiVendor vendor = new AiVendor();
        vendor.setId(2L);
        vendor.setVendorCode("test-vendor");
        vendor.setBaseUrl("http://localhost");
        vendor.setStatus(AiStatus.ENABLED.getCode());
        AiModelService models = mock(AiModelService.class);
        AiVendorService vendors = mock(AiVendorService.class);
        when(models.selectAiModelById(1L)).thenReturn(model);
        when(vendors.selectAiVendorById(2L)).thenReturn(vendor);
        when(engine.supportsStreaming()).thenReturn(true);
        when(keys.selectPlainKeyValue(anyLong())).thenReturn("test-key");
        when(memory.loadHistory(eq(7L), anyString())).thenReturn(List.of());
        when(router.selectOrder(7L, 2L, 1L, 3)).thenReturn(List.of(key(11L)));

        ReflectionTestUtils.setField(service, "aiModelService", models);
        ReflectionTestUtils.setField(service, "aiVendorService", vendors);
        ReflectionTestUtils.setField(service, "aiApiKeyService", keys);
        ReflectionTestUtils.setField(service, "aiCallLogMapper", logs);
        ReflectionTestUtils.setField(service, "apiKeyRouter", router);
        ReflectionTestUtils.setField(service, "circuitBreaker", breaker);
        ReflectionTestUtils.setField(service, "gatewayProperties", properties);
        ReflectionTestUtils.setField(service, "chatMemoryService", memory);
        ReflectionTestUtils.setField(service, "engines", Map.of("langchain4j", engine));
        request.setModelId(1L);
        request.setPrompt("hello");
        request.setConversationId("conversation-1");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void successfulStreamResetsConsecutiveFailures() {
        breaker.recordFailure(11L, 2, 60);
        when(engine.stream(any())).thenReturn(successfulStream());

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        verify(breaker).recordSuccess(11L);
        breaker.recordFailure(11L, 2, 60);
        assertFalse(breaker.isOpen(11L));
        assertEquals("answer", events.getFirst().delta());
        assertTrue(events.getLast().done());
        assertEquals(5, events.getLast().totalTokens());
        verify(memory).appendTurn(any(), eq("hello"), isNull(), eq("answer"), isNull());
        assertEquals(CallLogStatus.SUCCESS.getCode(), onlyLog().getStatus());
    }

    @Test
    void failoverSuccessResetsOnlySuccessfulKey() {
        twoKeys();
        when(engine.stream(any())).thenReturn(Flux.error(new IllegalStateException("unavailable")), successfulStream());

        service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        verify(breaker).recordFailure(11L, 2, 60);
        verify(breaker, never()).recordSuccess(11L);
        verify(breaker).recordSuccess(12L);
        AiCallLog row = onlyLog();
        assertEquals(12L, row.getApiKeyId());
        assertEquals(CallLogStatus.SUCCESS.getCode(), row.getStatus());
    }

    @Test
    void stopAfterFailoverWritesOnlyActiveKeyLog() {
        twoKeys();
        when(engine.stream(any())).thenReturn(Flux.error(new IllegalStateException("unavailable")), Flux.never());
        request.setRequestId("stop-after-failover");

        Disposable subscription = service.streamChat(request).subscribe();
        assertTrue(service.stopStream("stop-after-failover"));
        subscription.dispose();

        AiCallLog row = onlyLog();
        assertEquals(12L, row.getApiKeyId());
        assertEquals(CallLogStatus.FAIL.getCode(), row.getStatus());
        assertTrue(row.getErrorMsg().contains("用户主动停止输出"));
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
        verify(breaker, never()).recordSuccess(anyLong());
    }

    @Test
    void stopAfterMultipleFailoversStillWritesOneLog() {
        when(router.selectOrder(7L, 2L, 1L, 3)).thenReturn(List.of(key(11L), key(12L), key(13L)));
        when(engine.stream(any())).thenReturn(Flux.error(new IllegalStateException("first unavailable")),
                Flux.error(new IllegalStateException("second unavailable")), Flux.never());
        request.setRequestId("stop-after-multi-failover");

        Disposable subscription = service.streamChat(request).subscribe();
        assertTrue(service.stopStream("stop-after-multi-failover"));
        subscription.dispose();

        assertEquals(13L, onlyLog().getApiKeyId());
        verify(engine, times(3)).stream(any());
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
    }

    @Test
    void stopBeforeOutputDoesNotPersistMemory() {
        when(engine.stream(any())).thenReturn(Flux.never());
        request.setRequestId("stop-before-output");

        Disposable subscription = service.streamChat(request).subscribe();
        assertTrue(service.stopStream("stop-before-output"));
        subscription.dispose();

        assertEquals(11L, onlyLog().getApiKeyId());
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
        verify(breaker, never()).recordSuccess(anyLong());
        verify(breaker, never()).recordFailure(anyLong(), any(), any());
    }

    @Test
    void stopAfterPartialOutputPersistsPartialTurn() {
        Sinks.Many<EngineChatChunk> output = Sinks.many().unicast().onBackpressureBuffer();
        when(engine.stream(any())).thenReturn(output.asFlux());
        request.setRequestId("stop-partial");

        Disposable subscription = service.streamChat(request).subscribe();
        output.tryEmitNext(EngineChatChunk.thinking("先想一步", 0));
        output.tryEmitNext(EngineChatChunk.delta("partial"));
        assertTrue(service.stopStream("stop-partial"));
        subscription.dispose();

        verify(memory).appendTurn(argThat(meta -> meta != null
                        && "conversation-1".equals(meta.conversationId())
                        && meta.totalTokens() == null),
                eq("hello"), isNull(), eq("partial"), eq("先想一步"));
        assertEquals(CallLogStatus.FAIL.getCode(), onlyLog().getStatus());
    }

    @Test
    void clientDisconnectKeepsGeneratingAndPersistsFullTurn() {
        Sinks.Many<EngineChatChunk> output = Sinks.many().unicast().onBackpressureBuffer();
        when(engine.stream(any())).thenReturn(output.asFlux());
        request.setRequestId("close-browser");

        Disposable subscription = service.streamChat(request).subscribe();
        // 关闭浏览器/断开 SSE：只丢接收方，服务端生成不应被取消
        subscription.dispose();

        output.tryEmitNext(EngineChatChunk.delta("full "));
        output.tryEmitNext(EngineChatChunk.delta("answer"));
        output.tryEmitNext(EngineChatChunk.done(2, 3, 5));
        output.tryEmitComplete();

        verify(memory).appendTurn(argThat(meta -> meta != null
                        && "conversation-1".equals(meta.conversationId())
                        && Integer.valueOf(5).equals(meta.totalTokens())),
                eq("hello"), isNull(), eq("full answer"), isNull());
        assertEquals(CallLogStatus.SUCCESS.getCode(), onlyLog().getStatus());
    }

    @Test
    void partialOutputFailureDoesNotRetryOrWriteMemory() {
        twoKeys();
        when(engine.stream(any())).thenReturn(Flux.concat(Flux.just(EngineChatChunk.delta("partial")),
                Flux.error(new IllegalStateException("unavailable"))));

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        verify(engine, times(1)).stream(any());
        assertEquals("partial", events.getFirst().delta());
        assertTrue(events.getLast().done());
        assertEquals(CallLogStatus.FAIL.getCode(), onlyLog().getStatus());
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
        verify(breaker, never()).recordSuccess(anyLong());
    }

    @Test
    void thinkingChunksReachFrontendAndPersistAsReasoning() {
        when(engine.stream(any())).thenReturn(Flux.just(
                EngineChatChunk.thinking("先理清条件", 0),
                EngineChatChunk.thinking("再代入求值", 1),
                EngineChatChunk.delta("answer"),
                EngineChatChunk.done(2, 3, 5)));

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        assertEquals("先理清条件", events.getFirst().thinking());
        assertEquals(0, events.getFirst().thinkingRound());
        assertEquals(1, events.get(1).thinkingRound());
        assertEquals("answer", events.get(2).delta());
        assertTrue(events.getLast().done());
        // 两轮思考按轮次边界分段落库，正文仍是纯答案（思考不得拼进 content）
        verify(memory).appendTurn(any(), eq("hello"), isNull(), eq("answer"),
                eq("先理清条件\n\n再代入求值"));
    }

    @Test
    void thinkingOnlyOutputCountsAsEmittedAndBlocksFailover() {
        twoKeys();
        // 第一个密钥已吐思考过程：此刻换密钥重跑会让用户看到同一段思考出现两遍，必须就地失败而非静默 failover
        when(engine.stream(any())).thenReturn(
                Flux.concat(Flux.just(EngineChatChunk.thinking("已经在想", 0)),
                        Flux.error(new IllegalStateException("unavailable"))),
                successfulStream());

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        verify(engine, times(1)).stream(any());
        assertEquals("已经在想", events.getFirst().thinking());
        assertTrue(events.getLast().done());
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
    }

    @Test
    void reasoningOnlyStreamPromotesThinkingAsFinalAnswer() {
        // qwen3.5 等本地思考模型会把答案整段写进思考通道、正文通道全程为空（实测日志 chars=0 即此场景）
        when(engine.stream(any())).thenReturn(Flux.just(
                EngineChatChunk.thinking("整段都在思考里", 0),
                EngineChatChunk.done(2, 3, 5)));

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        assertEquals("整段都在思考里", events.getFirst().thinking());
        // done 之前把思考全文提升为正文增量补发，前端正文区不再空着
        assertEquals("整段都在思考里", events.get(1).delta());
        assertTrue(events.getLast().done());
        verify(memory).appendTurn(any(), eq("hello"), isNull(), eq("整段都在思考里"), eq("整段都在思考里"));
        assertEquals("整段都在思考里", onlyLog().getRespBody());
    }

    @Test
    void truncatedDoneChunkPropagatesToDoneEvent() {
        // 适配器自动续写仍补不全时标记截断，done 事件必须把标记带到前端提示用户回复「继续」
        when(engine.stream(any())).thenReturn(Flux.just(EngineChatChunk.delta("半截回答"),
                EngineChatChunk.done(2, 3, 5, true)));

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        assertTrue(events.getLast().done());
        assertTrue(events.getLast().truncated());
        assertEquals(5, events.getLast().totalTokens());
    }

    @Test
    void streamPersistsConversationEntryBeforeGeneration() {
        when(engine.stream(any())).thenReturn(Flux.never());

        service.streamChat(request).subscribe().dispose();

        // 流一开始就预建会话记录：慢模型生成期间切走再回列表，第一次提问的会话仍找得回来
        verify(memory).ensureConversation(argThat(meta -> meta != null
                && "conversation-1".equals(meta.conversationId())
                && Long.valueOf(7L).equals(meta.userId())), eq("hello"));
    }

    @Test
    void disposingCompletedStreamDoesNotWriteCancellationLog() {
        when(engine.stream(any())).thenReturn(successfulStream());

        Disposable subscription = service.streamChat(request).subscribe();
        subscription.dispose();

        assertEquals(CallLogStatus.SUCCESS.getCode(), onlyLog().getStatus());
    }

    @Test
    void synchronousChatStillRecordsSuccessAndMemory() {
        when(engine.chat(any())).thenReturn(new EngineChatResult("answer", null, 2, 3, 5));

        var response = service.chat(request);

        assertEquals("answer", response.getContent());
        assertEquals(5, response.getTotalTokens());
        verify(breaker).recordSuccess(11L);
        verify(memory).appendTurn(any(), eq("hello"), isNull(), eq("answer"), isNull());
        assertEquals(CallLogStatus.SUCCESS.getCode(), onlyLog().getStatus());
    }

    @Test
    void imageModelUsesSameConversationAndPersistsImageMarkdown() {
        AiModelService models = (AiModelService) ReflectionTestUtils.getField(service, "aiModelService");
        models.selectAiModelById(1L).setModelType("image");
        String content = "![生成的图片](</profile/generated/test.png>)";
        when(engine.stream(any())).thenReturn(Flux.just(EngineChatChunk.delta(content),
                EngineChatChunk.done(2, 3, 5)));

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        assertEquals(content, events.getFirst().delta());
        assertEquals("conversation-1", events.getLast().conversationId());
        assertTrue(events.getLast().done());
        verify(engine).stream(argThat(command -> "image".equals(command.modelType())));
        verify(memory).appendTurn(argThat(meta -> "conversation-1".equals(meta.conversationId())),
                eq("hello"), isNull(), eq(content), isNull());
        assertEquals(content, onlyLog().getRespBody());
    }

    @Test
    void failedImageGenerationDoesNotSilentlyRepeatTheWholeRequest() {
        AiModelService models = (AiModelService) ReflectionTestUtils.getField(service, "aiModelService");
        models.selectAiModelById(1L).setModelType("image");
        when(engine.stream(any())).thenReturn(Flux.error(new IllegalStateException("generation failed")));

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        verify(engine, times(1)).stream(any());
        assertTrue(events.getLast().done());
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
        assertEquals(CallLogStatus.FAIL.getCode(), onlyLog().getStatus());
    }

    @Test
    void unrelatedModelTypesRemainRejected() {
        AiModelService models = (AiModelService) ReflectionTestUtils.getField(service, "aiModelService");
        models.selectAiModelById(1L).setModelType("embedding");

        List<GatewayChatEvent> events = service.streamChat(request).collectList().block(Duration.ofSeconds(2));

        assertTrue(events.getFirst().delta().contains("暂不支持"));
        verify(engine, never()).stream(any());
        verify(memory, never()).appendTurn(any(), any(), any(), any(), any());
        // 路由校验没过就不该留下会话记录
        verify(memory, never()).ensureConversation(any(), any());
    }

    private AiCallLog onlyLog() {
        ArgumentCaptor<AiCallLog> captor = ArgumentCaptor.forClass(AiCallLog.class);
        verify(logs, times(1)).insertSelective(captor.capture());
        return captor.getValue();
    }

    private Flux<EngineChatChunk> successfulStream() {
        return Flux.just(EngineChatChunk.delta("answer"), EngineChatChunk.done(2, 3, 5));
    }

    private void twoKeys() {
        when(router.selectOrder(7L, 2L, 1L, 3)).thenReturn(List.of(key(11L), key(12L)));
    }

    private AiApiKey key(long id) {
        AiApiKey key = new AiApiKey();
        key.setId(id);
        key.setFailThreshold(2);
        key.setFailTimeout(60);
        return key;
    }
}
