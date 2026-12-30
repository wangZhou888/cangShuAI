package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.ClientCacheKeys;
import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.EngineChatResult;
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
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.output.TokenUsage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class LangChain4jSyncChatAdapterTest {

    private final OpenAiChatModel model = mock(OpenAiChatModel.class);
    private final ToolCallRecorder recorder = mock(ToolCallRecorder.class);
    private final AgentTool tool = mock(AgentTool.class);
    private final AiGatewayProperties properties = new AiGatewayProperties();
    private final List<List<ChatMessage>> requests = new ArrayList<>();
    private final List<ChatRequest> sentRequests = new ArrayList<>();
    private final Deque<ChatResponse> replies = new ArrayDeque<>();
    private LangChain4jSyncChatAdapter adapter;
    private EngineChatCommand command;

    @BeforeEach
    void setUp() {
        when(tool.name()).thenReturn("test_tool");
        when(tool.description()).thenReturn("Test tool");
        when(tool.paramSchema()).thenReturn(JsonObjectSchema.builder().build());
        when(tool.toJsonSchema()).thenReturn("{}");
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull())).thenReturn("{\"success\":true}");
        adapter = new LangChain4jSyncChatAdapter(new ToolRegistry(List.of(tool)), recorder, properties);
        command = new EngineChatCommand("http://localhost", "test-key", "test-model", "request-1",
                List.of(UserMessage.from("hello")), null, null, null, 120, List.of(tool), null, "chat", "test-vendor");
        @SuppressWarnings("unchecked")
        Map<String, OpenAiChatModel> cache =
                (Map<String, OpenAiChatModel>) ReflectionTestUtils.getField(adapter, "clientCache");
        cache.put(ClientCacheKeys.of(command), model);
        when(model.chat(any(ChatRequest.class))).thenAnswer(invocation -> {
            ChatRequest request = invocation.getArgument(0);
            requests.add(List.copyOf(request.messages()));
            sentRequests.add(request);
            return replies.removeFirst();
        });
    }

    @Test
    void iterationLimitClosesOutInsteadOfThrowing() {
        properties.getTools().setMaxIterations(1);
        replies.add(response(toolCalls(1), 2, 3));
        replies.add(response(AiMessage.from("基于已有结果的回答"), 4, 5));

        EngineChatResult result = adapter.chat(command);

        assertEquals("基于已有结果的回答", result.content());
        // 收口轮的 token 与工具轮次合并计费，不再另起一次调用
        assertEquals(6, result.promptTokens());
        assertEquals(8, result.completionTokens());
        assertEquals(14, result.totalTokens());
        assertEquals(2, requests.size());
        List<ChatMessage> closing = requests.getLast();
        assertInstanceOf(ToolExecutionResultMessage.class, closing.get(2));
        assertInstanceOf(UserMessage.class, closing.get(3));
        assertNoToolsSent();
        verify(recorder, times(1)).invoke(tool, "test_tool", "{}", null);
    }

    @Test
    void repeatedToolCallReusesCachedOutputWithoutSecondExecution() {
        // 阈值放到 5：本例只验证「重复不再打外部接口」，不让止损提前介入
        properties.getTools().setMaxRepeatCalls(5);
        replies.add(response(toolCalls(1), 2, 3));
        replies.add(response(toolCalls(1), 2, 3));
        replies.add(response(AiMessage.from("answer"), 4, 5));

        adapter.chat(command);

        assertEquals(3, requests.size());
        verify(recorder, times(1)).invoke(tool, "test_tool", "{}", null);
        List<ChatMessage> third = requests.getLast();
        ToolExecutionResultMessage reused = (ToolExecutionResultMessage) third.get(third.size() - 1);
        assertTrue(reused.text().contains("请勿重复调用"));
    }

    @Test
    void consecutiveToolFailuresCloseOut() {
        properties.getTools().setMaxConsecutiveFailures(1);
        when(recorder.invoke(eq(tool), eq("test_tool"), anyString(), isNull()))
                .thenReturn("{\"success\":false,\"message\":\"上游接口超时\"}");
        replies.add(response(toolCalls(1), 2, 3));
        replies.add(response(AiMessage.from("answer"), 4, 5));

        EngineChatResult result = adapter.chat(command);

        assertEquals("answer", result.content());
        assertEquals(2, requests.size());
        assertInstanceOf(UserMessage.class, requests.getLast().get(3));
        assertNoToolsSent();
    }

    private void assertNoToolsSent() {
        List<ToolSpecification> sent = sentRequests.getLast().toolSpecifications();
        assertTrue(sent == null || sent.isEmpty());
    }

    private ChatResponse response(AiMessage message, int input, int output) {
        return ChatResponse.builder().aiMessage(message).tokenUsage(new TokenUsage(input, output)).build();
    }

    private AiMessage toolCalls(int count) {
        List<ToolExecutionRequest> calls = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            calls.add(ToolExecutionRequest.builder().id("call-" + i).name("test_tool").arguments("{}").build());
        }
        return AiMessage.from(calls);
    }
}
