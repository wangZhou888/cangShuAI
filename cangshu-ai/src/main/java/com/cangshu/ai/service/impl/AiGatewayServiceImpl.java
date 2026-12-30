package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.ai.domain.AiCallLog;
import com.cangshu.ai.domain.AiModel;
import com.cangshu.ai.domain.AiSkill;
import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.enums.AiModelType;
import com.cangshu.ai.enums.AiSkillType;
import com.cangshu.ai.enums.AiStatus;
import com.cangshu.ai.enums.CallLogStatus;
import com.cangshu.ai.enums.GatewayEngine;
import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.dto.GatewayChatEvent;
import com.cangshu.ai.gateway.dto.GatewayChatRequest;
import com.cangshu.ai.gateway.dto.GatewayChatResponse;
import com.cangshu.ai.gateway.engine.*;
import com.cangshu.ai.gateway.memory.ChatMemoryService;
import com.cangshu.ai.gateway.route.ApiKeyRouter;
import com.cangshu.ai.gateway.route.KeyCircuitBreaker;
import com.cangshu.ai.gateway.rag.SkillRagService;
import com.cangshu.ai.gateway.skill.SkillPromptGuard;
import com.cangshu.ai.gateway.tool.AgentTool;
import com.cangshu.ai.gateway.tool.AiToolContext;
import com.cangshu.ai.gateway.tool.ToolRegistry;
import com.cangshu.ai.gateway.vision.VisionImageService;
import com.cangshu.ai.mapper.AiCallLogMapper;
import com.cangshu.ai.service.AiApiKeyService;
import com.cangshu.ai.service.AiGatewayService;
import com.cangshu.ai.service.AiModelService;
import com.cangshu.ai.service.AiSkillService;
import com.cangshu.ai.service.AiVendorService;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.IdUtils;
import com.cangshu.common.utils.IpUtils;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.ServletUtils;
import com.cangshu.common.utils.StringUtils;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ImageContent;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Sinks;
import reactor.util.retry.Retry;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

/**
 * AI 统一调用网关实现：LangChain4j 引擎（同步 + 流式）。
 * 调用链路：校验模型/厂商 → 密钥路由（权重抽样 + 熔断过滤 + 预解密）→ 引擎适配调用
 * （失败 failover 逐个切换密钥）→ 成功/失败均落 ai_call_log 留痕；
 * 密钥明文仅在内存中传递给引擎，绝不写日志、不回前端。
 * <p>
 * 错误处理约定：内部根因（SDK 异常、网络错误等英文技术信息）只进应用日志与
 * ai_call_log.error_msg，抛给前端的仅为用户可理解的提示，且按根因分类为
 * 连不上 / 密钥鉴权或额度 / 安全策略 / 超时中断 / 未知（见 {@link #classifyModelError}）；
 * 业务校验类 ServiceException（如"模型已停用"）本身面向用户，原样透出。
 */
@Slf4j
@Service
public class AiGatewayServiceImpl implements AiGatewayService {

    /**
     * req/resp 落库截断长度，防止超长提示词撑爆日志表
     */
    private static final int BODY_MAX_LENGTH = 4000;
    /**
     * 内部异常透出给用户的兜底文案
     */
    private static final String GENERIC_USER_ERROR = "系统异常，请稍后操作";

    /** 流式保活心跳间隔秒数：小于常见代理 proxy_read_timeout，长耗时下持续有数据帧避免被判超时 */
    private static final long HEARTBEAT_SECONDS = 15L;
    /** 流式「未产出任何增量」时的整体静默重试次数（配合密钥 failover，让用户只是等待而非看到错误） */
    private static final int STREAM_MAX_RETRY = 2;
    /** 重试与 failover 全部失败后透出给用户的软性文案（非技术错误、非超时） */
    private static final String STREAM_SOFT_MESSAGE = "抱歉，当前服务繁忙，请稍后重试～";
    /** 客户端链路ID合法格式：仅字母数字下划线短横线且≤64，防任意串进入日志/在途注册表键 */
    private static final Pattern REQUEST_ID_PATTERN = Pattern.compile("^[A-Za-z0-9_-]{1,64}$");

    /** 在途流式对话（requestId → 在途句柄）：关浏览器断开 SSE 不取消生成，只有 stopStream 才发停止信号 */
    private final Map<String, ActiveStream> activeStreams = new ConcurrentHashMap<>();

    @Resource
    private AiModelService aiModelService;
    @Resource
    private AiVendorService aiVendorService;
    @Resource
    private AiApiKeyService aiApiKeyService;
    /**
     * 网关直接走 Mapper 落日志，不经 AiCallLogService：
     * 后者的数据隔离会从登录线程上下文取 userId，而流式链路的落日志发生在
     * 模型 SDK 回调线程（无 SecurityContext），走 service 必然写入失败。
     */
    @Resource
    private AiCallLogMapper aiCallLogMapper;
    @Resource
    private ApiKeyRouter apiKeyRouter;
    @Resource
    private KeyCircuitBreaker circuitBreaker;
    @Resource
    private AiGatewayProperties gatewayProperties;
    @Resource
    private ChatMemoryService chatMemoryService;
    @Resource
    private ToolRegistry toolRegistry;
    @Resource
    private VisionImageService visionImageService;
    @Resource
    private AiSkillService aiSkillService;
    @Resource
    private SkillRagService skillRagService;

    /**
     * 引擎注册表：按 bean 名（langchain4j）自动注入全部 ChatEngine 实现
     */
    @Resource
    private Map<String, ChatEngine> engines;

    /**
     * 单次网关调用的路由上下文（同步/流式共用；userId 在路由时取自登录上下文，供异步回调线程落日志使用；
     * toolContext/tools 同样在登录请求线程捕获，工具在引擎回调线程执行时不得现取 SecurityContext；
     * images 是本轮图片已读盘转好的内容，failover 换密钥时不再重复读盘；
     * systemPrompt 是技能装配后的最终系统提示词（校验/拼装在请求线程完成，回调线程不再触碰技能））
     */
    private record RouteContext(String requestId, Long userId, GatewayChatRequest request, AiModel model,
                                AiVendor vendor,
                                String engineName, ChatEngine engine, Double temperature, String reqBody,
                                List<RoutedKey> keys, String conversationId, List<ChatMessage> history,
                                AiToolContext toolContext, List<AgentTool> tools, List<ImageContent> images,
                                String systemPrompt) {
    }

    /**
     * 候选密钥 + 预解密明文（解密失败的密钥在路由阶段即剔除，不参与 failover）
     */
    private record RoutedKey(AiApiKey apiKey, String plainKey) {
    }

    /**
     * 在途流式生成句柄：userId 用于停止接口校验归属，stopSignal 发出后经 takeUntilOther
     * 取消上游订阅并让对外数据流正常完结（避免 dispose 广播 CancellationException）
     */
    private record ActiveStream(Long userId, Sinks.One<Boolean> stopSignal) {
    }

    @Override
    public GatewayChatResponse chat(GatewayChatRequest request) {
        long start = System.currentTimeMillis();
        RouteContext route = resolveRoute(request);
        log.info("[AI网关] 同步调用开始 requestId={}, userId={}, model={}/{}, engine={}, 候选密钥={}",
                route.requestId(), route.userId(), route.vendor().getVendorCode(),
                route.model().getModelCode(), route.engineName(), route.keys().size());

        // 逐个候选密钥调用，失败即熔断计数并 failover 切换下一个
        RuntimeException lastError = null;
        RoutedKey lastTried = null;
        for (RoutedKey routedKey : route.keys()) {
            lastTried = routedKey;
            try {
                EngineChatResult result = route.engine().chat(buildCommand(route, routedKey));
                circuitBreaker.recordSuccess(routedKey.apiKey().getId());

                int costTime = (int) (System.currentTimeMillis() - start);
                writeCallLog(route, routedKey, result.content(),
                        result.promptTokens(), result.completionTokens(), result.totalTokens(),
                        null, costTime, CallLogStatus.SUCCESS);
                log.info("[AI网关] 同步调用成功 requestId={}, key={}, tokens={}/{}/{}, cost={}ms",
                        route.requestId(), ApiKeyRouter.describe(routedKey.apiKey()),
                        result.promptTokens(), result.completionTokens(), result.totalTokens(), costTime);
                // 成功的对话才写入会话记忆（半截失败不入历史）
                chatMemoryService.appendTurn(new ChatMemoryService.TurnMeta(route.userId(), route.conversationId(),
                                route.model().getId(), route.engineName(), route.requestId(),
                                result.promptTokens(), result.completionTokens(), result.totalTokens()),
                        route.request().getPrompt(), route.request().getImages(), result.content(),
                        result.reasoning());

                return createResponse(route, result, costTime);
            } catch (RuntimeException e) {
                circuitBreaker.recordFailure(routedKey.apiKey().getId(),
                        routedKey.apiKey().getFailThreshold(), routedKey.apiKey().getFailTimeout());
                lastError = e;
                log.warn("[AI网关] 密钥调用失败 requestId={}, key={}, 剩余候选={}, error={}",
                        route.requestId(), ApiKeyRouter.describe(routedKey.apiKey()),
                        route.keys().size() - route.keys().indexOf(routedKey) - 1, rootMessage(e), e);
            }
        }

        // 全部候选密钥失败：根因仅进日志与调用日志表，前端只给用户可理解的提示
        int costTime = (int) (System.currentTimeMillis() - start);
        log.error("[AI网关] 同步调用失败（候选密钥全部耗尽） requestId={}, model={}/{}, cost={}ms, 最后密钥={}",
                route.requestId(), route.vendor().getVendorCode(), route.model().getModelCode(),
                costTime, lastTried == null ? "-" : ApiKeyRouter.describe(lastTried.apiKey()), lastError);
        writeCallLog(route, lastTried, null, null, null, null, rootMessage(lastError),
                costTime, CallLogStatus.FAIL);
        throw new ServiceException(userVisibleMessage(lastError));
    }

    private static @NonNull GatewayChatResponse createResponse(RouteContext route, EngineChatResult result, int costTime) {
        GatewayChatResponse response = new GatewayChatResponse();
        response.setRequestId(route.requestId());
        response.setEngine(route.engineName());
        response.setVendorCode(route.vendor().getVendorCode());
        response.setModelCode(route.model().getModelCode());
        response.setContent(result.content());
        response.setReasoning(result.reasoning());
        response.setPromptTokens(result.promptTokens());
        response.setCompletionTokens(result.completionTokens());
        response.setTotalTokens(result.totalTokens());
        response.setCostTime(costTime);
        response.setConversationId(route.conversationId());
        return response;
    }

    @Override
    public Flux<GatewayChatEvent> streamChat(GatewayChatRequest request) {
        // 全程在 Flux 内消化错误：路由/校验/引擎不支持/调用失败均转为优雅 SSE 事件，
        // 绝不向容器抛异常（避免 SSE 响应已提交后，异步 dispatch 交给全局处理器写 JSON
        // 因 Accept=text/event-stream 无法协商而抛 HttpMediaTypeNotAcceptableException）
        return Flux.defer(() -> {
            RouteContext route;
            try {
                route = resolveRoute(request);
            } catch (ServiceException e) {
                // 业务校验类提示本身面向用户，软性下发而非抛给容器
                log.info("[AI网关] 流式调用前置校验未通过 msg={}", e.getMessage());
                return Flux.just(GatewayChatEvent.ofNotice(null, request.getConversationId(),
                        null, null, null, e.getMessage()));
            }
            if (!route.engine().supportsStreaming()) {
                return Flux.just(GatewayChatEvent.ofNotice(route.requestId(), route.conversationId(),
                        route.engineName(), route.vendor().getVendorCode(), route.model().getModelCode(),
                        "当前模型暂不支持流式输出，请稍后重试"));
            }
            // 会话记录在流开始时就预建：本地模型慢，整轮生成要几十秒到几分钟，而会话要等收口落库才出现在列表里，
            // 用户中途切走就再也找不到这个在跑的会话。生成彻底失败只会多一条空会话（可手动删除），比丢会话可接受
            chatMemoryService.ensureConversation(turnMeta(route, null), request.getPrompt());
            log.info("[AI网关] 流式调用开始 requestId={}, userId={}, model={}/{}, engine={}, 候选密钥={}",
                    route.requestId(), route.userId(), route.vendor().getVendorCode(),
                    route.model().getModelCode(), route.engineName(), route.keys().size());
            long start = System.currentTimeMillis();
            // 是否已产出真实增量：仅在「尚未产出任何内容」时才整体静默重试，避免重复下发
            AtomicBoolean emittedAny = new AtomicBoolean(false);
            // 只要连接已终结（完成/失败/停止）就摘除在途登记；同步源可能在 autoConnect 回调前就跑完，回调侧据此补删
            AtomicBoolean finished = new AtomicBoolean(false);
            Sinks.One<Boolean> stopSignal = Sinks.one();
            Flux<GatewayChatEvent> data = Flux.defer(() -> attemptStream(route, 0, start))
                    .doOnNext(ev -> {
                        if (!ev.done() && (StringUtils.isNotEmpty(ev.delta())
                                || StringUtils.isNotEmpty(ev.thinking()))) {
                            emittedAny.set(true);
                        }
                    })
                    // 未产出内容时指数退避静默整体重试（叠加在密钥 failover 之上），让用户只是等待而非看到错误。
                    // 超时不重试：同一条长回答重跑一次只会再撞一次上限，白白把用户按在「生成中」十几分钟
                    // 生图请求可能已计费，不再整体静默重试。
                    .retryWhen(Retry.backoff(STREAM_MAX_RETRY, Duration.ofSeconds(1))
                            .filter(t -> !emittedAny.get() && !isTimeoutLike(t)
                                    && !AiModelType.IMAGE.getCode().equalsIgnoreCase(route.model().getModelType())))
                    // 重试与 failover 全部失败：软性友好提示 + done 正常收尾，绝不抛给容器
                    .onErrorResume(error -> {
                        log.error("[AI网关] 流式调用最终失败（含静默重试）requestId={}, model={}/{}, 已下发增量={}",
                                route.requestId(), route.vendor().getVendorCode(),
                                route.model().getModelCode(), emittedAny.get(), error);
                        GatewayChatEvent notice = GatewayChatEvent.ofNotice(route.requestId(),
                                route.conversationId(), route.engineName(), route.vendor().getVendorCode(),
                                route.model().getModelCode(), streamFallbackMessage(error, emittedAny.get()));
                        GatewayChatEvent done = GatewayChatEvent.ofDone(route.requestId(), route.conversationId(),
                                route.engineName(), route.vendor().getVendorCode(), route.model().getModelCode(),
                                EngineChatChunk.done(null, null, null),
                                (int) (System.currentTimeMillis() - start));
                        return Flux.just(notice, done);
                    })
                    .doFinally(signal -> {
                        finished.set(true);
                        activeStreams.remove(route.requestId());
                    })
                    // 停止信号走正常完结路径：取消上游触发 doOnCancel 落已输出部分，下游收到 onComplete 而非错误
                    .takeUntilOther(stopSignal.asMono());
            // 生成与 SSE 连接解耦：publish + autoConnect 让上游模型订阅独立于 HTTP 订阅存活，
            // 用户关浏览器/断网只丢掉接收方，服务端继续把回答生成完并完整落库；
            // 只有前端点「停止」调用 stopStream 发出停止信号才会中断（走 attemptStream.doOnCancel 落已输出部分）
            Flux<GatewayChatEvent> detached = data.publish().autoConnect(1, connection -> {
                ActiveStream active = new ActiveStream(route.userId(), stopSignal);
                activeStreams.put(route.requestId(), active);
                if (finished.get()) {
                    activeStreams.remove(route.requestId(), active);
                }
            });
            return withHeartbeat(detached, route);
        });
    }

    @Override
    public boolean stopStream(String requestId) {
        if (StringUtils.isBlank(requestId)) {
            return false;
        }
        ActiveStream stream = activeStreams.get(requestId);
        // 仅发起人可停，避免凭 requestId 停掉他人对话
        if (stream == null || !Objects.equals(stream.userId(), SecurityUtils.getUserId())) {
            return false;
        }
        if (!activeStreams.remove(requestId, stream)) {
            return false;
        }
        stream.stopSignal().tryEmitValue(Boolean.TRUE);
        return true;
    }

    /**
     * 为数据流叠加保活心跳：publish 保证上游只订阅一次（不重复触发模型调用），
     * 心跳间隔内无数据时下发 heartbeat 帧维持连接，主数据流结束即停止心跳。
     */
    private Flux<GatewayChatEvent> withHeartbeat(Flux<GatewayChatEvent> data, RouteContext route) {
        return data.publish(shared -> Flux.merge(
                shared,
                Flux.interval(Duration.ofSeconds(HEARTBEAT_SECONDS))
                        .onBackpressureDrop()
                        .map(t -> GatewayChatEvent.ofHeartbeat(route.requestId(), route.conversationId(),
                                route.engineName(), route.vendor().getVendorCode(), route.model().getModelCode()))
                        .takeUntilOther(shared.ignoreElements())
        ));
    }

    /**
     * 流式最终失败时透出给用户的文案：业务 ServiceException 原样展示（可操作提示），
     * 其余底层异常按根因分类为中文提示；已下发过增量时说明「中断」，避免用户以为回答本就如此。
     */
    private String streamFallbackMessage(Throwable e, boolean partial) {
        if (e instanceof ServiceException && StringUtils.isNotBlank(e.getMessage())) {
            return e.getMessage();
        }
        return classifyModelError(e, gatewayProperties.getStreamTimeoutSeconds(), partial, STREAM_SOFT_MESSAGE);
    }

    /**
     * 第 attempt 个候选密钥的流式调用：增量转发 + done 汇总事件 + 未产出内容时的 failover
     */
    private Flux<GatewayChatEvent> attemptStream(RouteContext route, int attempt, long start) {
        List<RoutedKey> keys = route.keys();
        if (attempt >= keys.size()) {
            // 理论上不可达：最后一次失败已在 onErrorResume 中留痕并终止
            return Flux.error(new ServiceException("可用模型密钥已全部尝试失败，请稍后重试"));
        }
        RoutedKey routedKey = keys.get(attempt);
        // StringBuffer 而非 StringBuilder：doOnCancel 可能在取消线程上读取已产出内容落库，
        // 与引擎回调线程的 append 并发，需线程安全
        StringBuffer content = new StringBuffer();
        StringBuffer reasoning = new StringBuffer();
        // 落库的思考是一整段，用轮次边界换行分隔；前端流式渲染另按 thinkingRound 分块，不依赖这个分隔符
        AtomicInteger thinkingRound = new AtomicInteger(-1);
        AtomicBoolean emitted = new AtomicBoolean();
        AtomicReference<EngineChatChunk> doneRef = new AtomicReference<>();
        // 终态留痕只允许一次。实测上游正常终止后再 dispose 并不会触发 doOnCancel（Reactor 已清理订阅），
        // 完成/失败/取消本身互斥，这层护栏是防御性的：宁可少一条日志，也不给同一次调用写两行
        AtomicBoolean settled = new AtomicBoolean(false);
        // 本地思考模型（如 qwen3.5）可能把最终答案整段写进思考通道、正文通道全程为空：
        // 收口时把思考全文提升为正文补发并落库，否则用户只看到折叠的思考区、等不到回答
        AtomicReference<String> promoted = new AtomicReference<>();
        return route.engine().stream(buildCommand(route, routedKey))
                .doOnNext(chunk -> {
                    if (chunk.done()) {
                        doneRef.set(chunk);
                        return;
                    }
                    // 思考增量同样计入「已产出」：思考已下发后换密钥重跑，用户会看到同一段思考出现两遍
                    if (StringUtils.isNotEmpty(chunk.thinking())) {
                        int round = chunk.thinkingRound() == null ? 0 : chunk.thinkingRound();
                        if (reasoning.length() > 0 && thinkingRound.get() != round) {
                            reasoning.append("\n\n");
                        }
                        thinkingRound.set(round);
                        reasoning.append(chunk.thinking());
                        emitted.set(true);
                    }
                    if (StringUtils.isNotEmpty(chunk.delta())) {
                        content.append(chunk.delta());
                        emitted.set(true);
                    }
                })
                .filter(chunk -> !chunk.done())
                .map(chunk -> GatewayChatEvent.ofChunk(route.requestId(), route.conversationId(),
                        route.engineName(), route.vendor().getVendorCode(), route.model().getModelCode(), chunk))
                .doOnComplete(() -> {
                    if (!settled.compareAndSet(false, true)) {
                        return;
                    }
                    // 正文为空但思考有货：模型把答案全写在了思考通道，整段提升为正文
                    String answer = content.length() == 0 ? reasoning.toString() : content.toString();
                    if (content.length() == 0 && !answer.isEmpty()) {
                        promoted.set(answer);
                    }
                    circuitBreaker.recordSuccess(routedKey.apiKey().getId());
                    int costTime = (int) (System.currentTimeMillis() - start);
                    log.info("[AI网关] 流式调用成功 requestId={}, key={}, chars={}, cost={}ms",
                            route.requestId(), ApiKeyRouter.describe(routedKey.apiKey()),
                            answer.length(), costTime);
                    logStream(route, routedKey, answer, doneRef.get(), null, costTime,
                            CallLogStatus.SUCCESS);
                    // 流完整结束写入完整一轮记忆（中途失败/仅 failover 的不入历史；用户主动停止见 doOnCancel）
                    EngineChatChunk doneChunk = doneRef.get();
                    chatMemoryService.appendTurn(turnMeta(route, doneChunk),
                            route.request().getPrompt(), route.request().getImages(), answer,
                            reasoning.length() == 0 ? null : reasoning.toString());
                })
                .concatWith(Flux.defer(() -> {
                    List<GatewayChatEvent> tail = new ArrayList<>(2);
                    if (promoted.get() != null) {
                        tail.add(GatewayChatEvent.ofChunk(route.requestId(), route.conversationId(),
                                route.engineName(), route.vendor().getVendorCode(),
                                route.model().getModelCode(), EngineChatChunk.delta(promoted.get())));
                    }
                    EngineChatChunk done = doneRef.get();
                    tail.add(GatewayChatEvent.ofDone(route.requestId(), route.conversationId(),
                            route.engineName(), route.vendor().getVendorCode(), route.model().getModelCode(),
                            done == null ? EngineChatChunk.done(null, null, null) : done,
                            (int) (System.currentTimeMillis() - start)));
                    return Flux.fromIterable(tail);
                }))
                .onErrorResume(error -> {
                    circuitBreaker.recordFailure(routedKey.apiKey().getId(),
                            routedKey.apiKey().getFailThreshold(), routedKey.apiKey().getFailTimeout());
                    log.warn("[AI网关] 流式调用失败 requestId={}, key={}, emitted={}, error={}",
                            route.requestId(), ApiKeyRouter.describe(routedKey.apiKey()),
                            emitted.get(), rootMessage(error), error);
                    // 仅「首个增量都没产出」时才换密钥重试，避免已下发内容后换密钥造成重复
                    // （超时也照换：一轮没出字往往就是这把密钥的路由慢了，熔断器同时会计数）
                    if (!emitted.get() && attempt + 1 < keys.size()) {
                        // 已失败的候选不再参与取消留痕，避免取消向外层传播时重复记账。
                        settled.set(true);
                        return attemptStream(route, attempt + 1, start);
                    }
                    if (settled.compareAndSet(false, true)) {
                        logStream(route, routedKey, content.toString(), doneRef.get(),
                                rootMessage(error), (int) (System.currentTimeMillis() - start), CallLogStatus.FAIL);
                    }
                    // 原样上抛：根因类型留给最终 onErrorResume 分类，这里包装成 ServiceException
                    // 反而会让分类器把兜底文案当成业务提示直接透出
                    return Flux.error(error);
                })
                // 用户点「停止」（stopStream 发出停止信号，经 takeUntilOther 取消上游）：取消上游生成并落一条失败调用日志；
                // 关浏览器/断网不会走到这里（生成已在服务端脱离连接继续跑完并完整落库）
                .doOnCancel(() -> {
                    if (!settled.compareAndSet(false, true)) {
                        return;
                    }
                    int costTime = (int) (System.currentTimeMillis() - start);
                    log.info("[AI网关] 流式调用被用户停止 requestId={}, key={}, chars={}, cost={}ms",
                            route.requestId(), ApiKeyRouter.describe(routedKey.apiKey()),
                            content.length(), costTime);
                    logStream(route, routedKey, content.toString(), doneRef.get(),
                            "用户主动停止输出，已下发字数=" + content.length(), costTime, CallLogStatus.FAIL);
                    // 停止时把已下发部分落库，重新打开会话仍能回看当前已输出的内容
                    if (emitted.get()) {
                        chatMemoryService.appendTurn(turnMeta(route, null),
                                route.request().getPrompt(), route.request().getImages(),
                                content.toString(), reasoning.length() == 0 ? null : reasoning.toString());
                    }
                });
    }

    private ChatMemoryService.TurnMeta turnMeta(RouteContext route, EngineChatChunk done) {
        return new ChatMemoryService.TurnMeta(route.userId(), route.conversationId(), route.model().getId(),
                route.engineName(), route.requestId(),
                done == null ? null : done.promptTokens(),
                done == null ? null : done.completionTokens(),
                done == null ? null : done.totalTokens());
    }

    /**
     * 模型/厂商校验 + 引擎选择 + 密钥路由与预解密，同步与流式共用
     */
    private RouteContext resolveRoute(GatewayChatRequest request) {
        // 采用客户端链路ID（停止接口据此定位在途生成），格式不合法或未传则服务端生成
        String requestId = request.getRequestId() != null
                && REQUEST_ID_PATTERN.matcher(request.getRequestId()).matches()
                ? request.getRequestId() : IdUtils.simpleUUID();
        Long userId = SecurityUtils.getUserId();
        // 会话ID在此定稿：未传 conversationId 即新建。工具明细与调用日志都按 requestId+conversationId 归链，
        // 必须和登录人信息一样在请求线程捕获后才能带到 SDK 回调线程
        String conversationId = StringUtils.isNotBlank(request.getConversationId())
                ? request.getConversationId() : IdUtils.randomUUID();
        // agent 工具上下文与工具列表：必须在登录请求线程捕获（IP 取当前请求，回退登录缓存 IP）
        AiToolContext toolContext = null;
        List<AgentTool> tools = List.of();
        if (gatewayProperties.getTools().isEnabled()) {
            LoginUser loginUser = SecurityUtils.getLoginUser();
            String loginIp = IpUtils.getIpAddr(ServletUtils.getRequest());
            if (StringUtils.isBlank(loginIp) || "unknown".equalsIgnoreCase(loginIp)) {
                loginIp = loginUser.getIpaddr();
            }
            String nickname = loginUser.getUser() != null ? loginUser.getUser().getNickName() : null;
            toolContext = new AiToolContext(userId, nickname, loginIp, requestId, conversationId);
            tools = toolRegistry.enabledTools();
        }

        AiModel model = aiModelService.selectAiModelById(request.getModelId());
        if (model == null) {
            throw new ServiceException("模型不存在");
        }
        if (!AiStatus.ENABLED.matches(model.getStatus())) {
            throw new ServiceException("模型【" + model.getModelName() + "】已停用");
        }
        if (!AiModelType.supportsGatewayChat(model.getModelType())) {
            throw new ServiceException("网关暂不支持【" + model.getModelType() + "】类型的模型调用");
        }
        AiVendor vendor = aiVendorService.selectAiVendorById(model.getVendorId());
        if (vendor == null) {
            throw new ServiceException("模型归属厂商不存在");
        }
        if (!AiStatus.ENABLED.matches(vendor.getStatus())) {
            throw new ServiceException("厂商【" + vendor.getVendorName() + "】已停用");
        }

        // 引擎标识取自 bean 名
        String engineName = StringUtils.isNotBlank(request.getEngine())
                ? request.getEngine() : gatewayProperties.getEngine();
        ChatEngine engine = resolveEngine(engineName);
        List<AiApiKey> candidateKeys = apiKeyRouter.selectOrder(userId, vendor.getId(), model.getId(),
                Math.max(1, gatewayProperties.getMaxFailover()));

        // 预解密候选密钥：个别密文损坏的密钥跳过并告警，不参与 failover
        List<RoutedKey> routedKeys = new ArrayList<>(candidateKeys.size());
        for (AiApiKey key : candidateKeys) {
            try {
                routedKeys.add(new RoutedKey(key, aiApiKeyService.selectPlainKeyValue(key.getId())));
            } catch (RuntimeException e) {
                log.warn("[AI网关] 密钥解密失败已跳过 requestId={}, key={}, error={}",
                        requestId, ApiKeyRouter.describe(key), e.getMessage());
            }
        }
        if (routedKeys.isEmpty()) {
            log.error("[AI网关] 候选密钥均无法解密 requestId={}, userId={}, vendorId={}, candidateCount={}",
                    requestId, userId, vendor.getId(), candidateKeys.size());
            throw new ServiceException("候选密钥均无法解密，请重新录入密钥");
        }

        // 图片输入：只有多模态模型认图。地址必须在此刻读盘物化成 base64——一是厂商抓不到我们的内网地址，
        // 把 URL 交给模型等于让它看一张打不开的图；二是 failover 换密钥时不必反复读盘
        List<ImageContent> images = List.of();
        List<String> imageUrls = request.getImages();
        if (imageUrls != null && !imageUrls.isEmpty()) {
            if (!gatewayProperties.getVision().isEnabled()) {
                throw new ServiceException("图片输入功能已关闭，请去掉图片后重试");
            }
            if (!AiModelType.MULTIMODAL.getCode().equalsIgnoreCase(model.getModelType())) {
                throw new ServiceException("模型【" + model.getModelName() + "】不支持图片输入，"
                        + "请改选多模态模型，或去掉图片后再发送");
            }
            images = visionImageService.readForTurn(imageUrls);
            log.info("[AI网关] 图片输入已就绪 requestId={}, 张数={}", requestId, images.size());
        }

        // 温度请求未指定时回退模型默认温度
        Double temperature = request.getTemperature() != null
                ? request.getTemperature()
                : (model.getDefaultTemperature() != null ? model.getDefaultTemperature().doubleValue() : null);
        String reqBody = StringUtils.substring(JsonUtils.toJsonString(request), 0, BODY_MAX_LENGTH);

        // 技能：只认「当前登录人自己创建且启用」的技能（selectUsableSkill 内校验），
        // 内容经 SkillPromptGuard 注入隔离后与请求系统提示词装配为本轮最终 system prompt；
        // rag 技能额外检索知识库相关分块（检索失败内部降级为空，不阻断对话）
        AiSkill skill = request.getSkillId() != null
                ? aiSkillService.selectUsableSkill(request.getSkillId(), userId) : null;
        List<String> retrieved = List.of();
        if (skill != null && AiSkillType.RAG.matches(skill.getSkillType())) {
            retrieved = skillRagService.retrieve(skill, request.getPrompt());
        }
        String systemPrompt = SkillPromptGuard.compose(skill, request.getSystemPrompt(), retrieved);
        if (skill != null) {
            log.info("[AI网关] 技能已生效 requestId={}, skillId={}, skillName={}, type={}, 检索命中={}",
                    requestId, skill.getId(), skill.getSkillName(), skill.getSkillType(), retrieved.size());
        }

        // 会话记忆：加载窗口内历史（Redis 命中失败自动从 DB 重建）
        List<ChatMessage> history = chatMemoryService.loadHistory(userId, conversationId);
        log.debug("[AI网关] 会话记忆 requestId={}, conversationId={}, 历史消息={}",
                requestId, conversationId, history.size());
        return new RouteContext(requestId, userId, request, model, vendor, engineName, engine,
                temperature, reqBody, routedKeys, conversationId, history, toolContext, tools, images,
                systemPrompt);
    }

    private EngineChatCommand buildCommand(RouteContext route, RoutedKey routedKey) {
        GatewayChatRequest request = route.request();
        // 完整待发送列表 = 本轮 system（含技能装配结果） + 会话历史窗口 + 本轮 user（文字 + 本轮图片）
        List<ChatMessage> messages =
                ChatMessageFactory.build(route.systemPrompt(), route.history(), request.getPrompt(),
                        route.images());
        return new EngineChatCommand(route.vendor().getBaseUrl(), routedKey.plainKey(),
                route.model().getModelCode(), route.requestId(), messages,
                route.temperature(), request.getMaxTokens(), request.getReasoningEffort(),
                gatewayProperties.getTimeoutSeconds(),
                route.tools(), route.toolContext(), route.model().getModelType(),
                route.vendor().getVendorCode());
    }

    private ChatEngine resolveEngine(String engineName) {
        ChatEngine engine = engines.get(engineName);
        if (engine == null) {
            throw new ServiceException("不支持的调用引擎【" + engineName + "】，可选：" + GatewayEngine.registeredNames());
        }
        return engine;
    }

    /**
     * 流式链路落日志：从 done chunk 提取 token 用量
     */
    private void logStream(RouteContext route, RoutedKey routedKey, String content,
                           EngineChatChunk done, String errorMsg, int costTime, CallLogStatus status) {
        writeCallLog(route, routedKey, content,
                done == null ? null : done.promptTokens(),
                done == null ? null : done.completionTokens(),
                done == null ? null : done.totalTokens(),
                errorMsg, costTime, status);
    }

    /**
     * 写调用日志：日志本身失败不阻断主流程，但必须留痕便于排查
     */
    private void writeCallLog(RouteContext route, RoutedKey routedKey, String respBody,
                              Integer promptTokens, Integer completionTokens, Integer totalTokens,
                              String errorMsg, int costTime, CallLogStatus status) {
        AiApiKey apiKey = routedKey == null ? null : routedKey.apiKey();
        try {
            AiCallLog callLog = new AiCallLog();
            callLog.setUserId(route.userId());
            callLog.setApiKeyId(apiKey == null ? null : apiKey.getId());
            callLog.setVendorId(route.vendor().getId());
            callLog.setModelId(route.model().getId());
            callLog.setRequestId(route.requestId());
            callLog.setPromptTokens(promptTokens);
            callLog.setCompletionTokens(completionTokens);
            callLog.setTotalTokens(totalTokens);
            callLog.setReqBody(route.reqBody());
            callLog.setRespBody(respBody == null ? null
                    : StringUtils.substring(respBody, 0, BODY_MAX_LENGTH));
            callLog.setErrorMsg(errorMsg == null ? null
                    : StringUtils.substring(errorMsg, 0, BODY_MAX_LENGTH));
            callLog.setCostTime(costTime);
            callLog.setStatus(status.getCode());
            callLog.setCreateBy("ai-gateway");
            callLog.setCreateTime(LocalDateTime.now());
            callLog.setRemark("engine=" + route.engineName()
                    + (apiKey == null ? "" : ", key=" + ApiKeyRouter.describe(apiKey)));
            aiCallLogMapper.insertSelective(callLog);
        } catch (RuntimeException e) {
            // 留痕失败不影响网关返回，但必须打日志，否则调用记录丢失无从排查
            log.error("[AI网关] 调用日志写入失败 requestId={}, status={}", route.requestId(), status, e);
        }
    }

    /**
     * 前端可见错误文案（同步链路）：
     * ServiceException 是我们主动抛出的面向用户的业务提示，原样透出；
     * 其余底层异常（SDK/网络/协议等英文技术信息）按根因分类为中文可操作提示，
     * 详细根因已按 requestId 记入应用日志与 ai_call_log.error_msg。
     */
    private String userVisibleMessage(Throwable e) {
        if (e instanceof ServiceException && StringUtils.isNotBlank(e.getMessage())) {
            return e.getMessage();
        }
        return classifyModelError(e, gatewayProperties.getTimeoutSeconds(), false, GENERIC_USER_ERROR);
    }

    /**
     * 底层异常分类：只产出用户看得懂、知道下一步该干什么的中文提示，绝不透英文根因。
     * 关键字取自异常链的类名与消息（LangChain4j 会把 HttpClient 的 IOException 包成
     * LangChain4jException: closed，根因才是 Stream N cancelled / timed out），
     * 匹配顺序即优先级：连不上 → 密钥鉴权/额度 → 安全策略 → 超时，越具体的信号越靠前，
     * 避免把 401/连不上误报成超时（超时信号 closed/cancel 较宽泛，放最后判）。
     *
     * @param limitSeconds 该链路的单次往返超时秒数（仅超时文案需要）
     * @param partial      是否已向前端下发过增量：已下发时要说明「中断」，否则用户会以为回答本就如此
     * @param fallback     分类未命中时的兜底文案（同步/流式各有各的既有口径）
     */
    private String classifyModelError(Throwable e, int limitSeconds, boolean partial, String fallback) {
        String chain = causeChainText(e);
        if (containsAny(chain, "connection refused", "unknownhost", "unknown host", "no route to host",
                "network is unreachable", "connect timed out", "connection reset", "unable to handle request")) {
            return "无法连接模型服务，请检查服务器网络或该厂商的 Base URL 配置是否正确。";
        }
        // 状态码只认带分隔符的形态（"401 " / "429:"），否则消息里的 12401ms 这类数字会被误判成鉴权失败
        if (containsAny(chain, "401 ", "401:", "403 ", "403:", "429 ", "429:",
                "unauthorized", "authentication", "invalid api key", "incorrect api key", "invalid_api_key",
                "arrearage", "quota", "insufficient", "too many requests", "rate limit")) {
            return "模型密钥鉴权或额度异常（可能已过期、欠费或触发限流），已尝试切换其它密钥仍不可用，"
                    + "请联系管理员在「AI厂商」里检查该密钥。";
        }
        if (containsAny(chain, "inappropriate content", "content_filter", "content policy")) {
            return "内容触发了模型侧安全策略被拒绝，请调整提问后重试。";
        }
        if (containsTimeoutSignal(chain)) {
            return partial
                    ? "本次回答内容较长，单次模型往返超过 " + limitSeconds
                        + " 秒被中断，上方内容是已生成的部分。可缩小问题范围后重试，或由管理员调大流式超时配置。"
                    : "模型 " + limitSeconds + " 秒内未返回结果，本次已中断，请稍后重试或缩小问题范围。";
        }
        return fallback;
    }

    /** 判断异常链是否指向超时/响应流被切断（用于分类文案与是否静默重试） */
    private static boolean isTimeoutLike(Throwable e) {
        return containsTimeoutSignal(causeChainText(e));
    }

    /**
     * 超时信号关键字。{@code JdkClientHttpRequest.TimeoutHandler} 到点直接 close 响应体，
     * 上层看到的是 IOException: closed / Stream N cancelled，而不是 HttpTimeoutException，
     * 所以三类信号都要认。
     */
    private static boolean containsTimeoutSignal(String chain) {
        return containsAny(chain, "timeout", "timed out", "sockettimeout", "closed", "cancel");
    }

    /** 拼接异常链上的类名与消息（小写），供关键字分类；最多下探 10 层防自引用成环 */
    private static String causeChainText(Throwable e) {
        StringBuilder text = new StringBuilder();
        Throwable current = e;
        for (int depth = 0; current != null && depth < 10; depth++) {
            text.append(current.getClass().getSimpleName()).append(' ')
                    .append(StringUtils.defaultString(current.getMessage())).append(' ');
            Throwable cause = current.getCause();
            current = cause == current ? null : cause;
        }
        return text.toString().toLowerCase(Locale.ROOT);
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 取根因信息（仅用于日志与调用日志表，不透出给前端）
     */
    private String rootMessage(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        String msg = root.getMessage();
        return StringUtils.isBlank(msg) ? root.getClass().getSimpleName() : msg;
    }
}
