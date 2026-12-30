package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.ClientCacheKeys;
import com.cangshu.ai.gateway.engine.EngineChatChunk;
import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.adapter.StreamChatAdapter;
import com.cangshu.ai.gateway.tool.AgentTool;
import com.cangshu.ai.gateway.tool.AiToolContext;
import com.cangshu.ai.gateway.tool.ToolCallRecorder;
import com.cangshu.ai.gateway.tool.ToolRegistry;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.PartialThinking;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import dev.langchain4j.model.openai.OpenAiChatRequestParameters;
import dev.langchain4j.model.openai.OpenAiStreamingChatModel;
import dev.langchain4j.model.output.FinishReason;
import dev.langchain4j.model.output.TokenUsage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.FluxSink;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * LangChain4j 流式适配器：OpenAiStreamingChatModel 是回调式 API（onPartialResponse /
 * onCompleteResponse / onError），这里经 Flux.create 桥接为响应式流：
 * 回调增量发射 delta/thinking chunk（两条独立内容通道），完成回调补发携带 token 用量的 done chunk。
 * 思考过程需 returnThinking(true) 才会从 SSE 帧里走出来：LangChain4j 默认 false，
 * 此时 ChatCompletionEventDispatcher 直接丢弃 reasoning_content，前端只会表现为「迟迟不出字」。
 * 下发工具时由本适配器驱动流式工具循环：每轮以 ChatRequest 携带 toolSpecifications，
 * 本轮 onCompleteResponse 若含 tool_calls 则就地执行工具、追加消息后再次发起流式调用，
 * 因此工具轮次之间的正文仍是逐增量下发，而非等全篇生成后一次性给出。
 * 轮次用尽或 {@link ToolLoopGuard} 判定空转止损时不再上抛业务异常（那会让已经流出去的内容全部作废），
 * 而是补一轮不带工具的调用，让模型基于已拿到的工具结果直接作答。
 * 本地模型（如 qwen3.5）常在表格、代码块写到一半时提前停止却回报 finish_reason=stop，
 * 用户看到「没输出完就结束了」：收口判定处据此自动补一轮「从断点续写」（限次防失控），
 * 但自动补请求只对 {@code autoContinueVendors} 白名单（默认本地 ollama）放行——
 * 第三方 API 按 token 计费，判错一次就多烧一轮，非白名单厂商仅在 done 块标记 truncated，
 * 由前端提示用户可自行回复「继续」。
 * <p>取消传播：LangChain4j 不提供在途请求的 abort，但工具循环的每一步都可中断——
 * 订阅被取消（客户端关页面、网络中断、容器异步超时）后置位 cancelled，
 * 此后不再下发增量、不再执行剩余工具、不再发起下一轮模型调用，
 * 避免用户早已离开却把整组工具轮次跑完白花 token 与外部接口配额。
 */
@Slf4j
@Component
public class LangChain4jStreamChatAdapter implements StreamChatAdapter {

    /** 疑似截断后的自动续写上限：只补正文不解决真问题（模型反复早停），超限交由前端提示手动「继续」 */
    private static final int MAX_CONTINUATIONS = 2;
    private static final String CONTINUE_INSTRUCTION =
            "你的上一条回答在结尾处被截断。请从中断处直接续写剩余内容，不要重复已输出的部分，也不要重新开头或寒暄。";

    private final Map<String, OpenAiStreamingChatModel> clientCache = new ConcurrentHashMap<>();
    private final ToolRegistry toolRegistry;
    private final ToolCallRecorder toolCallRecorder;
    private final AiGatewayProperties gatewayProperties;

    public LangChain4jStreamChatAdapter(ToolRegistry toolRegistry, ToolCallRecorder toolCallRecorder,
                                        AiGatewayProperties gatewayProperties) {
        this.toolRegistry = toolRegistry;
        this.toolCallRecorder = toolCallRecorder;
        this.gatewayProperties = gatewayProperties;
    }

    @Override
    public Flux<EngineChatChunk> stream(EngineChatCommand command) {
        // 流式不用 command.timeoutSeconds()（同步口径）：该值会落到 HttpClient 的一次性响应上限，
        // 长回答会被腰斩，故流式单独取更宽的 streamTimeoutSeconds，工具循环每轮各自计一次
        int timeoutSeconds = Math.max(1, gatewayProperties.getStreamTimeoutSeconds());
        OpenAiStreamingChatModel streamingModel = clientCache.computeIfAbsent(
                ClientCacheKeys.of(command) + ":stream", key ->
                        OpenAiStreamingChatModel.builder()
                                .baseUrl(command.baseUrl())
                                .apiKey(command.apiKey())
                                .modelName(command.modelCode())
                                .timeout(Duration.ofSeconds(timeoutSeconds))
                                .temperature(command.temperature())
                                .maxTokens(command.maxTokens())
                                // 恒为 true 而非按档位开关：不支持思考的模型本就不会触发思考回调，
                                // 而该开关若进客户端缓存指纹，同一模型的每个档位都会各建一份连接池
                                .returnThinking(true)
                                .build());
        List<ToolSpecification> specs = command.hasTools()
                ? LangChain4jTools.toSpecifications(command.tools()) : List.of();
        // BUFFER 策略消化回调线程与订阅者速率差；每次订阅独立触发一轮（或一组工具轮次）模型调用，
        // cancelled 也随之独立——它只描述本次订阅，绝不能放进 command 或客户端缓存里
        return Flux.create(sink -> {
            LoopState loop = new LoopState(new ArrayList<>(command.messages()), specs,
                    new ToolLoopGuard(gatewayProperties.getTools()), new AtomicBoolean(false),
                    new AtomicInteger(0));
            sink.onCancel(() -> {
                loop.cancelled().set(true);
                log.info("[AI网关] 流式订阅已取消（客户端断开），终止后续增量与工具轮次 requestId={}, model={}",
                        command.requestId(), command.modelCode());
            });
            streamRound(sink, streamingModel, command, loop, 0, null, null, false);
        });
    }

    /**
     * 单次订阅的工具循环状态，随轮次递归一起传递。
     * 必须按订阅创建：适配器是单例，缓存或取消标志进了字段就会跨会话串用。
     */
    private record LoopState(List<ChatMessage> messages, List<ToolSpecification> specs,
                             ToolLoopGuard guard, AtomicBoolean cancelled, AtomicInteger continuations) {
    }

    /**
     * 发起一轮流式模型调用。closingReason 非空即表示这是收口轮：本轮不再下发工具，
     * 并把停止原因连同「直接作答」的提示一起补成一条用户消息。
     * forceNoTools 用于截断续写轮：调用方已自行补好续写提示，本轮同样不再下发工具。
     */
    private void streamRound(FluxSink<EngineChatChunk> sink, OpenAiStreamingChatModel streamingModel,
                             EngineChatCommand command, LoopState loop, int iteration, TokenUsage accumulated,
                             String closingReason, boolean forceNoTools) {
        // 取消可能发生在最后一个工具执行期间，发起下一轮前必须重新检查。
        if (loop.cancelled().get() || sink.isCancelled()) {
            return;
        }
        List<ChatMessage> messages = loop.messages();
        // 收口/续写轮不带工具规格：模型看不到工具就不会再回 tool_calls，正文必然在本轮落地
        List<ToolSpecification> specs = closingReason == null && !forceNoTools ? loop.specs() : List.of();
        if (closingReason != null) {
            messages.add(UserMessage.from(closingReason + ToolLoopGuard.CLOSE_OUT_INSTRUCTION));
        }
        ChatRequest.Builder request = ChatRequest.builder().messages(messages);
        if (!specs.isEmpty()) {
            request.toolSpecifications(specs);
        }
        // 档位放请求级而非模型构造参数：同一客户端实例可服务不同档位，不必为此分裂缓存
        if (StringUtils.isNotBlank(command.reasoningEffort())) {
            request.parameters(OpenAiChatRequestParameters.builder()
                    .reasoningEffort(command.reasoningEffort())
                    .build());
        }
        streamingModel.chat(request.build(), new StreamingChatResponseHandler() {
            @Override
            public void onPartialResponse(String partialResponse) {
                if (!loop.cancelled().get() && StringUtils.isNotEmpty(partialResponse)) {
                    sink.next(EngineChatChunk.delta(partialResponse));
                }
            }

            // 思考增量与正文分通道下发：前端据此渲染可折叠思考区，正文照旧走 markdown 区。
            // 轮次取 iteration——多轮工具调用每轮各有一段思考，混成一段会让用户看不出哪段思考对应哪次工具调用
            @Override
            public void onPartialThinking(PartialThinking partialThinking) {
                if (!loop.cancelled().get() && partialThinking != null
                        && StringUtils.isNotEmpty(partialThinking.text())) {
                    sink.next(EngineChatChunk.thinking(partialThinking.text(), iteration));
                }
            }

            @Override
            public void onCompleteResponse(ChatResponse completeResponse) {
                if (loop.cancelled().get()) {
                    log.info("[AI网关] 订阅取消后本轮模型才返回，不再执行工具与后续轮次 requestId={}, iteration={}",
                            command.requestId(), iteration);
                    return;
                }
                TokenUsage usage = accumulate(accumulated, completeResponse.tokenUsage());
                AiMessage ai = completeResponse.aiMessage();
                // 本轮是终答轮（不带工具，或带工具但模型直接回了正文）：先判截断再收尾
                if (specs.isEmpty() || !ai.hasToolExecutionRequests()) {
                    boolean truncated = isTruncatedAnswer(completeResponse, ai.text());
                    // 自动续写只对白名单厂商（默认本地 ollama）放行：第三方 API 按 token 计费，
                    // 判错一次就多烧一轮请求，宁可在 done 上打标让用户自行回复「继续」
                    if (truncated && autoContinueAllowed(command.vendorCode())
                            && StringUtils.isNotBlank(ai.text())
                            && loop.continuations().get() < MAX_CONTINUATIONS) {
                        loop.continuations().incrementAndGet();
                        log.info("[AI网关] 疑似输出截断，自动续写 requestId={}, round={}, finishReason={}, chars={}",
                                command.requestId(), loop.continuations().get(),
                                finishReason(completeResponse), ai.text().length());
                        messages.add(ai);
                        messages.add(UserMessage.from(CONTINUE_INSTRUCTION));
                        streamRound(sink, streamingModel, command, loop, iteration, usage, null, true);
                        return;
                    }
                    finish(sink, usage, truncated);
                    return;
                }
                messages.add(ai);
                int maxIterations = Math.max(1, gatewayProperties.getTools().getMaxIterations());
                if (iteration + 1 >= maxIterations) {
                    // 本轮的工具请求还悬在消息里：协议要求每个 tool_call 都有一条结果消息，
                    // 缺了它连收口那一轮都会被上游判 400，所以先按「未执行」补齐再收口
                    for (ToolExecutionRequest toolCall : ai.toolExecutionRequests()) {
                        messages.add(ToolExecutionResultMessage.from(toolCall, ToolLoopGuard.NOT_EXECUTED));
                    }
                    log.warn("[AI网关] 流式工具调用轮次用尽，改为无工具收口 requestId={}, rounds={}",
                            command.requestId(), maxIterations);
                    streamRound(sink, streamingModel, command, loop, iteration + 1, usage,
                            "工具调用轮次已达上限（" + maxIterations + "）。", false);
                    return;
                }
                AiToolContext context = command.toolContext();
                for (ToolExecutionRequest toolCall : ai.toolExecutionRequests()) {
                    // 工具是外部 HTTP 调用，单个可达十几秒：逐个执行前再判一次，取消即不再打后续接口
                    if (loop.cancelled().get()) {
                        log.info("[AI网关] 订阅已取消，跳过剩余工具 tool={}, requestId={}, iteration={}",
                                toolCall.name(), command.requestId(), iteration);
                        return;
                    }
                    String cached = loop.guard().cachedOutput(toolCall.name(), toolCall.arguments());
                    if (cached != null) {
                        log.info("[AI网关] LangChain4j 流式重复工具调用直接复用上次结果 requestId={}, tool={}",
                                command.requestId(), toolCall.name());
                        messages.add(ToolExecutionResultMessage.from(toolCall, loop.guard().repeatOutput(cached)));
                        continue;
                    }
                    AgentTool tool = toolRegistry.find(toolCall.name());
                    log.info("[AI网关] LangChain4j 流式执行工具 requestId={}, tool={}, args={}",
                            command.requestId(), toolCall.name(), toolCall.arguments());
                    String output = toolCallRecorder.invoke(tool, toolCall.name(), toolCall.arguments(), context);
                    loop.guard().recordOutput(toolCall.name(), toolCall.arguments(), output);
                    messages.add(ToolExecutionResultMessage.from(toolCall, output));
                }
                String stopReason = loop.guard().stopReason();
                if (stopReason != null) {
                    log.warn("[AI网关] 流式工具循环止损收口 requestId={}, reason={}, rounds={}",
                            command.requestId(), stopReason, iteration + 1);
                }
                streamRound(sink, streamingModel, command, loop, iteration + 1, usage, stopReason, false);
            }

            @Override
            public void onError(Throwable error) {
                if (loop.cancelled().get()) {
                    // 订阅已取消，sink 无处再收错误（编排层的取消分支已落日志），只留应用日志便于排查
                    log.info("[AI网关] 订阅取消后本轮报错已忽略 requestId={}, iteration={}, error={}",
                            command.requestId(), iteration, error.getMessage());
                    return;
                }
                sink.error(error);
            }
        });
    }

    /** TokenUsage 是不可变对象，add 返回新实例，必须回存 */
    private TokenUsage accumulate(TokenUsage accumulated, TokenUsage current) {
        if (current == null) {
            return accumulated;
        }
        return accumulated == null ? current : accumulated.add(current);
    }

    private FinishReason finishReason(ChatResponse response) {
        return response.metadata() == null ? null : response.metadata().finishReason();
    }

    /** 该厂商是否在自动续写白名单内（忽略大小写；空厂商编码按不放行处理） */
    private boolean autoContinueAllowed(String vendorCode) {
        List<String> vendors = gatewayProperties.getAutoContinueVendors();
        return vendorCode != null && vendors != null
                && vendors.stream().anyMatch(v -> v != null && vendorCode.equalsIgnoreCase(v.trim()));
    }

    /**
     * 终答是否疑似被截断。两层判据：
     * LENGTH 是厂商明说的截断；Ollama 对 qwen3.5 实测会「表格写一半就 stop」，故对 STOP 再做文本形态启发式。
     * 判错一次的代价是多一轮续写（有上限封顶），比让用户拿到半截答案可接受。
     */
    private boolean isTruncatedAnswer(ChatResponse response, String text) {
        return finishReason(response) == FinishReason.LENGTH || looksTruncated(text);
    }

    /** 正文以未闭合结构收尾：半开的代码围栏、悬空的连接标点、只有表头没有分隔行的表格 */
    static boolean looksTruncated(String text) {
        if (StringUtils.isBlank(text)) {
            return false;
        }
        String t = text.stripTrailing();
        if (countOccurrences(t, "```") % 2 == 1) {
            return true;
        }
        // 表格：以 | 收尾且全文没有分隔行（|---|），说明表头刚打完就停了
        if (t.endsWith("|") && t.contains("|") && !hasTableRowSeparator(t)) {
            return true;
        }
        char last = t.charAt(t.length() - 1);
        return "，,、；;：:（(【[《“\"'".indexOf(last) >= 0;
    }

    private static int countOccurrences(String text, String token) {
        int count = 0;
        int index = text.indexOf(token);
        while (index >= 0) {
            count++;
            index = text.indexOf(token, index + token.length());
        }
        return count;
    }

    /** markdown 表格分隔行：单元格内容全为 -/: 且至少两个单元格线，如 |---|---| 或 | :--- | ---: | */
    private static boolean hasTableRowSeparator(String text) {
        for (String line : text.split("\n")) {
            String s = line.strip();
            if (s.length() < 3 || s.charAt(0) != '|' || s.charAt(s.length() - 1) != '|') {
                continue;
            }
            String body = s.substring(1, s.length() - 1).replace("|", "");
            if (!body.isBlank() && body.chars().allMatch(c -> c == '-' || c == ':' || c == ' ')) {
                return true;
            }
        }
        return false;
    }

    private void finish(FluxSink<EngineChatChunk> sink, TokenUsage usage, boolean truncated) {
        sink.next(EngineChatChunk.done(
                usage == null ? null : usage.inputTokenCount(),
                usage == null ? null : usage.outputTokenCount(),
                usage == null ? null : usage.totalTokenCount(), truncated));
        sink.complete();
    }
}
