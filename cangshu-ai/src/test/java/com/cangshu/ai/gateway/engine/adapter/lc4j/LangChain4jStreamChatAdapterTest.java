package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.ClientCacheKeys;
import com.cangshu.ai.gateway.engine.EngineChatChunk;
import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.tool.AgentTool;
import com.cangshu.ai.gateway.tool.ToolCallRecorder;
import com.cangshu.ai.gateway.tool.ToolRegistry;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.request.ChatRequestParameters;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.ChatResponseMetadata;
import dev.langchain4j.model.chat.response.PartialThinking;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.openai.OpenAiChatRequestParameters;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.model.output.FinishReason;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Subscription;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.Disposable;
import reactor.core.publisher.BaseSubscriber;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LangChain4jStreamChatAdapterTest {

    private final OpenAiStreamingChatModel model = mock(OpenAiStreamingChatModel.class);
    private final ToolCallRecorder recorder = mock(ToolCallRecorder.class);
    private final AgentTool tool = mock(AgentTool.class);
    private final AiGatewayProperties properties = new AiGatewayProperties();
    private final List<List<ChatMessage>> requests = new ArrayList<>();
    private final List<ChatRequest> sentRequests = new ArrayList<>();
    private final List<StreamingChatResponseHandler> handlers = new ArrayList<>();
    private LangChain4jStreamChatAdapter adapter;
    private EngineChatCommand command;

    @BeforeEach
    void setUp() {
        when(tool.name()).thenReturn("test_tool");
        when(tool.description()).thenReturn("Test tool");
        when(tool.paramSchema()).thenReturn(JsonObjectSchema.builder().build());
        when(tool.toJsonSchema()).thenReturn("{}");
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull())).thenReturn("{}");
        adapter = new LangChain4jStreamChatAdapter(new ToolRegistry(List.of(tool)), recorder, properties);
        command = new EngineChatCommand("http://localhost", "test-key", "test-model", "request-1",
                List.of(UserMessage.from("hello")), null, null, null, 120, List.of(tool), null, "chat", "ollama");
        @SuppressWarnings("unchecked")
        Map<String, OpenAiStreamingChatModel> cache =
                (Map<String, OpenAiStreamingChatModel>) ReflectionTestUtils.getField(adapter, "clientCache");
        cache.put(ClientCacheKeys.of(command) + ":stream", model);
        doAnswer(invocation -> {
            ChatRequest request = invocation.getArgument(0);
            requests.add(List.copyOf(request.messages()));
            sentRequests.add(request);
            handlers.add(invocation.getArgument(1));
            return null;
        }).when(model).chat(any(ChatRequest.class), any(StreamingChatResponseHandler.class));
    }

    @Test
    void streamsTextAndCompletesWithUsage() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        adapter.stream(command).subscribe(chunks::add, error::set);

        handlers.getFirst().onPartialResponse("answer");
        handlers.getFirst().onCompleteResponse(response(AiMessage.from("answer"), 2, 3));

        assertNull(error.get());
        assertEquals(2, chunks.size());
        assertEquals("answer", chunks.getFirst().delta());
        assertTrue(chunks.getLast().done());
        assertEquals(5, chunks.getLast().totalTokens());
        verifyNoInteractions(recorder);
    }

    @Test
    void executesToolsAndAccumulatesUsage() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        adapter.stream(command).subscribe(chunks::add);

        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));
        assertEquals(2, requests.size());
        assertEquals(3, requests.getLast().size());
        handlers.getLast().onPartialResponse("answer");
        handlers.getLast().onCompleteResponse(response(AiMessage.from("answer"), 4, 5));

        assertEquals(6, chunks.getLast().promptTokens());
        assertEquals(8, chunks.getLast().completionTokens());
        assertEquals(14, chunks.getLast().totalTokens());
        verify(recorder).invoke(tool, "test_tool", "{}", null);
    }

    @Test
    void eachSubscriptionStartsWithOriginalMessages() {
        Flux<EngineChatChunk> stream = adapter.stream(command);
        stream.subscribe();
        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));
        handlers.getLast().onCompleteResponse(response(AiMessage.from("answer"), 4, 5));

        Disposable second = stream.subscribe();
        try {
            assertEquals(command.messages(), requests.getLast());
            assertEquals(1, command.messages().size());
        } finally {
            second.dispose();
        }
    }

    @Test
    void overlappingSubscriptionsDoNotShareToolMessages() {
        Flux<EngineChatChunk> stream = adapter.stream(command);
        Disposable first = stream.subscribe();
        Disposable second = stream.subscribe();
        try {
            handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));
            handlers.get(1).onCompleteResponse(response(toolCalls(1), 2, 3));

            assertEquals(4, requests.size());
            assertEquals(3, requests.get(2).size());
            assertEquals(3, requests.get(3).size());
            assertEquals(1, command.messages().size());
        } finally {
            first.dispose();
            second.dispose();
        }
    }

    @Test
    void cancellationDuringLastToolDoesNotStartNextModelRound() {
        AtomicReference<Disposable> subscription = new AtomicReference<>();
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull())).thenAnswer(invocation -> {
            subscription.get().dispose();
            return "{}";
        });
        subscription.set(adapter.stream(command).subscribe());

        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));

        assertEquals(1, requests.size());
        verify(recorder).invoke(tool, "test_tool", "{}", null);
    }

    @Test
    void cancellationDuringToolSkipsRemainingTools() {
        AtomicReference<Disposable> subscription = new AtomicReference<>();
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull())).thenAnswer(invocation -> {
            subscription.get().dispose();
            return "{}";
        });
        subscription.set(adapter.stream(command).subscribe());

        handlers.getFirst().onCompleteResponse(response(toolCalls(2), 2, 3));

        assertEquals(1, requests.size());
        verify(recorder, times(1)).invoke(tool, "test_tool", "{}", null);
    }

    @Test
    void immediateCancellationDoesNotCallModel() {
        adapter.stream(command).subscribe(new BaseSubscriber<>() {
            @Override
            protected void hookOnSubscribe(Subscription subscription) {
                cancel();
            }
        });

        assertTrue(requests.isEmpty());
    }

    @Test
    void thinkingEmitsOwnChunksTaggedWithModelRound() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        adapter.stream(command).subscribe(chunks::add);

        handlers.getFirst().onPartialThinking(new PartialThinking("第一轮在想"));
        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));
        handlers.getLast().onPartialThinking(new PartialThinking("第二轮在想"));
        handlers.getLast().onPartialResponse("answer");
        handlers.getLast().onCompleteResponse(response(AiMessage.from("answer"), 4, 5));

        assertEquals("第一轮在想", chunks.getFirst().thinking());
        assertEquals(0, chunks.getFirst().thinkingRound());
        assertNull(chunks.getFirst().delta());
        assertEquals("第二轮在想", chunks.get(1).thinking());
        assertEquals(1, chunks.get(1).thinkingRound());
        assertEquals("answer", chunks.get(2).delta());
        assertTrue(chunks.getLast().done());
    }

    @Test
    void cancelledSubscriptionDropsThinkingChunks() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        Disposable subscription = adapter.stream(command).subscribe(chunks::add);
        subscription.dispose();

        handlers.getFirst().onPartialThinking(new PartialThinking("不该再下发"));

        assertTrue(chunks.isEmpty());
    }

    @Test
    void reasoningEffortGoesOnRequestNotClientCacheKey() {
        EngineChatCommand effortCommand = new EngineChatCommand(command.baseUrl(), command.apiKey(),
                command.modelCode(), command.requestId(), command.messages(), command.temperature(),
                command.maxTokens(), "high", command.timeoutSeconds(), command.tools(),
                command.toolContext(), command.modelType(), command.vendorCode());
        // 档位不进缓存指纹：同一份客户端实例即可服务不同档位，否则每个档位各建一份连接池
        assertEquals(ClientCacheKeys.of(command), ClientCacheKeys.of(effortCommand));

        adapter.stream(effortCommand).subscribe();

        ChatRequestParameters sent = sentRequests.getFirst().parameters();
        assertInstanceOf(OpenAiChatRequestParameters.class, sent);
        assertEquals("high", ((OpenAiChatRequestParameters) sent).reasoningEffort());
    }

    @Test
    void absentReasoningEffortAttachesNoOpenAiParameters() {
        adapter.stream(command).subscribe();

        assertFalse(sentRequests.getFirst().parameters() instanceof OpenAiChatRequestParameters);
    }

    @Test
    void modelErrorsReachSubscriber() {
        AtomicReference<Throwable> error = new AtomicReference<>();
        adapter.stream(command).subscribe(chunk -> fail("Unexpected chunk"), error::set);
        RuntimeException expected = new IllegalStateException("model unavailable");

        handlers.getFirst().onError(expected);

        assertSame(expected, error.get());
        verifyNoInteractions(recorder);
    }

    @Test
    void iterationLimitClosesOutWithToolFreeRound() {
        properties.getTools().setMaxIterations(1);
        List<EngineChatChunk> chunks = new ArrayList<>();
        AtomicReference<Throwable> error = new AtomicReference<>();
        adapter.stream(command).subscribe(chunks::add, error::set);

        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));

        // 不再上抛业务异常作废已流出的内容，而是补一轮无工具的调用让模型收口
        assertNull(error.get());
        assertEquals(2, requests.size());
        verifyNoInteractions(recorder);
        List<ChatMessage> closing = requests.getLast();
        // 悬空的 tool_calls 必须先补结果消息，否则无工具的收口请求会被上游按协议判 400
        assertInstanceOf(AiMessage.class, closing.get(1));
        assertInstanceOf(ToolExecutionResultMessage.class, closing.get(2));
        assertInstanceOf(UserMessage.class, closing.get(3));
        assertNoToolSpecificationsSent();

        handlers.getLast().onPartialResponse("基于已有结果的回答");
        handlers.getLast().onCompleteResponse(response(AiMessage.from("基于已有结果的回答"), 4, 5));
        // 收口轮的正文照常增量下发，done 带两轮累加后的用量
        assertEquals("基于已有结果的回答", chunks.getFirst().delta());
        assertTrue(chunks.getLast().done());
        assertEquals(14, chunks.getLast().totalTokens());
    }

    @Test
    void repeatedToolCallReusesCachedOutputWithoutSecondExecution() {
        // 阈值放到 5：本例只验证「重复不再打外部接口」，不让止损提前介入
        properties.getTools().setMaxRepeatCalls(5);
        adapter.stream(command).subscribe();

        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));
        handlers.get(1).onCompleteResponse(response(toolCalls(1), 2, 3));

        assertEquals(3, requests.size());
        verify(recorder, times(1)).invoke(tool, "test_tool", "{}", null);
        List<ChatMessage> third = requests.getLast();
        ToolExecutionResultMessage reused = (ToolExecutionResultMessage) third.get(third.size() - 1);
        assertTrue(reused.text().contains("请勿重复调用"));
    }

    @Test
    void consecutiveToolFailuresStopSendingTools() {
        properties.getTools().setMaxConsecutiveFailures(1);
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull()))
                .thenReturn("{\"success\":false,\"message\":\"上游接口超时\"}");
        AtomicReference<Throwable> error = new AtomicReference<>();
        adapter.stream(command).subscribe(chunk -> {
        }, error::set);

        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));

        assertNull(error.get());
        assertEquals(2, requests.size());
        assertInstanceOf(UserMessage.class, requests.getLast().get(3));
        assertNoToolSpecificationsSent();
    }

    @Test
    void toolFailureBelowBudgetKeepsCallingTools() {
        properties.getTools().setMaxConsecutiveFailures(3);
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull()))
                .thenReturn("{\"success\":false,\"message\":\"上游接口超时\"}");
        adapter.stream(command).subscribe();

        handlers.getFirst().onCompleteResponse(response(toolCalls(1), 2, 3));

        assertEquals(2, requests.size());
        List<ToolSpecification> sent = sentRequests.getLast().toolSpecifications();
        assertFalse(sent == null || sent.isEmpty());
    }

    @Test
    void lengthFinishReasonTriggersToolFreeContinuationRound() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        adapter.stream(command).subscribe(chunks::add);

        // LENGTH 是厂商明说的截断：正文补半截也照样自动续一轮
        handlers.getFirst().onPartialResponse("黄金行情如下：");
        handlers.getFirst().onCompleteResponse(
                response(AiMessage.from("黄金行情如下："), 2, 3, FinishReason.LENGTH));

        assertEquals(2, requests.size());
        List<ChatMessage> continuation = requests.getLast();
        assertInstanceOf(AiMessage.class, continuation.get(1));
        assertInstanceOf(UserMessage.class, continuation.get(2));
        assertTrue(((UserMessage) continuation.get(2)).singleText().contains("截断"));
        // 续写轮不带工具，避免模型借续写再拐进 tool_calls 死循环
        assertNoToolSpecificationsSent();

        // 续写轮补全了表头缺失的分隔行与数据行：形态完整，不再判截断
        handlers.getLast().onPartialResponse("\n|---|---|\n| 伦敦金 | 美元/盎司 |");
        handlers.getLast().onCompleteResponse(
                response(AiMessage.from("| 市场 | 单位 |\n|---|---|\n| 伦敦金 | 美元/盎司 |"),
                        4, 5, FinishReason.STOP));

        // 续写轮正常收尾：done 不标截断，用量为两轮累加
        assertTrue(chunks.getLast().done());
        assertFalse(chunks.getLast().truncated());
        assertEquals(14, chunks.getLast().totalTokens());
    }

    @Test
    void stoppedMidTableContinuesTwiceThenFlagsTruncated() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        adapter.stream(command).subscribe(chunks::add);

        // 实测形态：qwen3.5 表格只打完表头就回报 STOP，靠文本启发式识别
        for (int round = 1; round <= 3; round++) {
            handlers.getLast().onCompleteResponse(response(AiMessage.from("| 市场 | 单位 |"), 2, 3));
            if (round <= 2) {
                assertEquals(round + 1, requests.size());
            }
        }

        // 续写上限 2 次：第三次仍判截断时不再续，done 标 truncated 交给前端提示手动「继续」
        assertEquals(3, requests.size());
        assertTrue(chunks.getLast().done());
        assertTrue(chunks.getLast().truncated());
    }

    @Test
    void vendorOutsideWhitelistNeverFiresExtraContinuationRequest() {
        // 第三方 API 按 token 计费：判出截断也绝不自动补请求，只在 done 打标交由用户决定是否回复「继续」
        EngineChatCommand remote = new EngineChatCommand(command.baseUrl(), command.apiKey(),
                command.modelCode(), command.requestId(), command.messages(), command.temperature(),
                command.maxTokens(), command.reasoningEffort(), command.timeoutSeconds(), command.tools(),
                command.toolContext(), command.modelType(), "deepseek");
        List<EngineChatChunk> chunks = new ArrayList<>();
        adapter.stream(remote).subscribe(chunks::add);

        handlers.getFirst().onCompleteResponse(
                response(AiMessage.from("答案被截断"), 2, 3, FinishReason.LENGTH));

        assertEquals(1, requests.size());
        assertTrue(chunks.getLast().done());
        assertTrue(chunks.getLast().truncated());
    }

    @Test
    void wellFormedStopDoesNotTriggerContinuation() {
        List<EngineChatChunk> chunks = new ArrayList<>();
        adapter.stream(command).subscribe(chunks::add);

        handlers.getFirst().onCompleteResponse(
                response(AiMessage.from("结论如上。"), 2, 3, FinishReason.STOP));

        assertEquals(1, requests.size());
        assertTrue(chunks.getLast().done());
        assertFalse(chunks.getLast().truncated());
    }

    @Test
    void truncationHeuristicCutsHalfOpenStructuresOnly() {
        assertTrue(LangChain4jStreamChatAdapter.looksTruncated("| 市场 | 单位 |"));
        assertTrue(LangChain4jStreamChatAdapter.looksTruncated("代码如下\n```java\nint x = 1;"));
        assertTrue(LangChain4jStreamChatAdapter.looksTruncated("接下来看，"));
        assertFalse(LangChain4jStreamChatAdapter.looksTruncated("说明\n| 市场 | 单位 |\n|---|---|\n| 伦敦金 | 美元/盎司 |"));
        assertFalse(LangChain4jStreamChatAdapter.looksTruncated("完整的一句话。"));
        assertFalse(LangChain4jStreamChatAdapter.looksTruncated("```java\nint x = 1;\n```"));
    }

    private void assertNoToolSpecificationsSent() {
        List<ToolSpecification> sent = sentRequests.getLast().toolSpecifications();
        assertTrue(sent == null || sent.isEmpty());
    }

    private ChatResponse response(AiMessage message, int input, int output) {
        return ChatResponse.builder().aiMessage(message).tokenUsage(new TokenUsage(input, output)).build();
    }

    private ChatResponse response(AiMessage message, int input, int output, FinishReason finishReason) {
        // ChatResponse 不允许 metadata 与顶层 tokenUsage 并存：用量随 metadata 一起给
        return ChatResponse.builder().aiMessage(message)
                .metadata(ChatResponseMetadata.builder().finishReason(finishReason)
                        .tokenUsage(new TokenUsage(input, output)).build())
                .build();
    }

    private AiMessage toolCalls(int count) {
        List<ToolExecutionRequest> calls = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            calls.add(ToolExecutionRequest.builder().id("call-" + i).name("test_tool").arguments("{}").build());
        }
        return AiMessage.from(calls);
    }
}
