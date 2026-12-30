package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.ClientCacheKeys;
import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.EngineChatResult;
import com.cangshu.ai.gateway.engine.adapter.SyncChatAdapter;
import com.cangshu.ai.gateway.tool.AgentTool;
import com.cangshu.ai.gateway.tool.AiToolContext;
import com.cangshu.ai.gateway.tool.ToolCallRecorder;
import com.cangshu.ai.gateway.tool.ToolRegistry;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.model.openai.OpenAiChatRequestParameters;
import dev.langchain4j.model.output.TokenUsage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * LangChain4j 同步适配器：OpenAiChatModel 动态构建（builder 对 null 字段视为未设置）。
 * LangChain4j 的 ChatModel 不自动执行工具，下发工具时由本适配器驱动手动循环：
 * 模型返回 tool_calls → 执行工具 → 追加 AiMessage+工具结果消息 → 再调模型，直至产出正文。
 * 轮次用尽或空转止损都不再作废整段回答，而是补一轮无工具请求让模型基于已有结果收口
 * （止损口径见 {@link ToolLoopGuard}）。
 */
@Slf4j
@Component
public class LangChain4jSyncChatAdapter implements SyncChatAdapter {

    private final Map<String, OpenAiChatModel> clientCache = new ConcurrentHashMap<>();
    private final ToolRegistry toolRegistry;
    private final ToolCallRecorder toolCallRecorder;
    private final AiGatewayProperties gatewayProperties;

    public LangChain4jSyncChatAdapter(ToolRegistry toolRegistry, ToolCallRecorder toolCallRecorder,
                                      AiGatewayProperties gatewayProperties) {
        this.toolRegistry = toolRegistry;
        this.toolCallRecorder = toolCallRecorder;
        this.gatewayProperties = gatewayProperties;
    }

    @Override
    public EngineChatResult chat(EngineChatCommand command) {
        OpenAiChatModel chatModel = clientCache.computeIfAbsent(ClientCacheKeys.of(command), key ->
                OpenAiChatModel.builder()
                        .baseUrl(command.baseUrl())
                        .apiKey(command.apiKey())
                        .modelName(command.modelCode())
                        .timeout(Duration.ofSeconds(command.timeoutSeconds()))
                        .temperature(command.temperature())
                        .maxTokens(command.maxTokens())
                        // 与流式适配器一致：不打开则 reasoning_content 在解析阶段就被丢弃
                        .returnThinking(true)
                        .build());
        List<ChatMessage> messages = new ArrayList<>(command.messages());
        if (!command.hasTools()) {
            // 走 ChatRequest 重载而非 chat(List)：思考档位是请求级参数，List 重载无处安放
            return toResult(chatModel.chat(chatRequest(messages, command, null)));
        }
        return chatWithTools(chatModel, command, messages);
    }

    /** 组装单次请求：工具规格与思考档位都挂在请求级，避免为不同档位复制客户端实例 */
    private ChatRequest chatRequest(List<ChatMessage> messages, EngineChatCommand command,
                                    List<ToolSpecification> specs) {
        ChatRequest.Builder builder = ChatRequest.builder().messages(messages);
        if (specs != null && !specs.isEmpty()) {
            builder.toolSpecifications(specs);
        }
        if (StringUtils.isNotBlank(command.reasoningEffort())) {
            builder.parameters(OpenAiChatRequestParameters.builder()
                    .reasoningEffort(command.reasoningEffort())
                    .build());
        }
        return builder.build();
    }

    /** 手动工具调用循环（包内共享给流式适配器） */
    EngineChatResult chatWithTools(OpenAiChatModel chatModel, EngineChatCommand command, List<ChatMessage> messages) {
        List<ToolSpecification> specs = LangChain4jTools.toSpecifications(command.tools());
        AiToolContext context = command.toolContext();
        ToolLoopGuard guard = new ToolLoopGuard(gatewayProperties.getTools());
        int maxIterations = Math.max(1, gatewayProperties.getTools().getMaxIterations());
        TokenUsage accumulated = null;
        String content = null;
        StringBuilder reasoning = new StringBuilder();

        for (int iteration = 0; iteration < maxIterations; iteration++) {
            ChatResponse response = chatModel.chat(chatRequest(messages, command, specs));
            if (response.tokenUsage() != null) {
                accumulated = accumulated == null ? response.tokenUsage() : accumulated.add(response.tokenUsage());
            }
            AiMessage ai = response.aiMessage();
            messages.add(ai);
            content = ai.text();
            appendReasoning(reasoning, ai.thinking());
            if (!ai.hasToolExecutionRequests()) {
                return toResult(response, content, accumulated, reasoning);
            }
            for (ToolExecutionRequest request : ai.toolExecutionRequests()) {
                String cached = guard.cachedOutput(request.name(), request.arguments());
                if (cached != null) {
                    log.info("[AI网关] LangChain4j 重复工具调用直接复用上次结果 requestId={}, tool={}",
                            command.requestId(), request.name());
                    messages.add(ToolExecutionResultMessage.from(request, guard.repeatOutput(cached)));
                    continue;
                }
                AgentTool tool = toolRegistry.find(request.name());
                log.info("[AI网关] LangChain4j 执行工具 requestId={}, tool={}, args={}",
                        command.requestId(), request.name(), request.arguments());
                String output = toolCallRecorder.invoke(tool, request.name(), request.arguments(), context);
                guard.recordOutput(request.name(), request.arguments(), output);
                messages.add(ToolExecutionResultMessage.from(request, output));
            }
            String stopReason = guard.stopReason();
            if (stopReason != null) {
                log.warn("[AI网关] 工具循环止损收口 requestId={}, reason={}, rounds={}",
                        command.requestId(), stopReason, iteration + 1);
                return closeOut(chatModel, command, messages, accumulated, reasoning, stopReason);
            }
        }
        log.warn("[AI网关] 工具调用轮次用尽，改为无工具收口 requestId={}, rounds={}",
                command.requestId(), maxIterations);
        return closeOut(chatModel, command, messages, accumulated, reasoning,
                "工具调用轮次已达上限（" + maxIterations + "）。");
    }

    /**
     * 收口：再发一轮不带工具的请求，让模型基于已拿到的工具结果作答。
     * 工具循环耗尽时不再整段作废——此时外部数据大多已在 messages 里，报错只会让用户看不到任何结论。
     */
    private EngineChatResult closeOut(OpenAiChatModel chatModel, EngineChatCommand command, List<ChatMessage> messages,
                                      TokenUsage accumulated, StringBuilder reasoning, String stopReason) {
        messages.add(UserMessage.from(stopReason + ToolLoopGuard.CLOSE_OUT_INSTRUCTION));
        ChatResponse response = chatModel.chat(chatRequest(messages, command, List.of()));
        if (response.tokenUsage() != null) {
            accumulated = accumulated == null ? response.tokenUsage() : accumulated.add(response.tokenUsage());
        }
        AiMessage ai = response.aiMessage();
        appendReasoning(reasoning, ai.thinking());
        return toResult(response, ai.text(), accumulated, reasoning);
    }

    private EngineChatResult toResult(ChatResponse response) {
        AiMessage ai = response.aiMessage();
        return toResult(response, ai.text(), response.tokenUsage(),
                new StringBuilder(nullToEmpty(ai.thinking())));
    }

    private EngineChatResult toResult(ChatResponse response, String content, TokenUsage usage,
                                      StringBuilder reasoning) {
        Integer promptTokens = usage == null ? null : usage.inputTokenCount();
        Integer completionTokens = usage == null ? null : usage.outputTokenCount();
        Integer totalTokens = usage == null ? null : usage.totalTokenCount();
        if (content == null) {
            throw new ServiceException("LangChain4j 引擎未返回有效内容");
        }
        return new EngineChatResult(content, reasoning.length() == 0 ? null : reasoning.toString(),
                promptTokens, completionTokens, totalTokens);
    }

    /** 工具循环每轮各有一段思考，按轮次顺序拼成一个区块（同步模式无流式分段需求） */
    private void appendReasoning(StringBuilder reasoning, String round) {
        if (StringUtils.isEmpty(round)) {
            return;
        }
        if (reasoning.length() > 0) {
            reasoning.append("\n\n");
        }
        reasoning.append(round);
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
