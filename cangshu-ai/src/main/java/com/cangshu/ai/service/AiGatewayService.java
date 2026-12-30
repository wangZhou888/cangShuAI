package com.cangshu.ai.service;

import com.cangshu.ai.gateway.dto.GatewayChatEvent;
import com.cangshu.ai.gateway.dto.GatewayChatRequest;
import com.cangshu.ai.gateway.dto.GatewayChatResponse;
import reactor.core.publisher.Flux;

/**
 * AI 统一调用网关业务接口。
 * 基于 LangChain4j 引擎（含同步/流式适配器）：
 * 按库表中的厂商/模型/密钥动态路由，提供负载均衡、故障转移、内存熔断与调用日志留痕能力。
 */
public interface AiGatewayService {

    /**
     * 发起一次网关对话调用（同步）。
     * 路由失败或全部候选密钥调用失败时抛 ServiceException，且失败同样落 ai_call_log。
     */
    GatewayChatResponse chat(GatewayChatRequest request);

    /**
     * 发起一次网关对话调用（流式，SSE 事件源）。
     * 路由/密钥解密等同步前置校验失败直接抛 ServiceException；
     * 流式 failover 仅在「尚未产出任何增量内容」时切换下一候选密钥，
     * 结束后（成功/失败）均落 ai_call_log。
     * 生成与 SSE 连接解耦：客户端断开不中断生成，服务端继续跑完并完整落库。
     */
    Flux<GatewayChatEvent> streamChat(GatewayChatRequest request);

    /**
     * 停止指定流式对话（仅发起人可停）：取消服务端生成并把已输出部分落库。
     * 客户端断开连接不会走这里——断连后服务端继续生成直至完整落库。
     *
     * @param requestId 发起流式对话时的链路ID（GatewayChatRequest.requestId）
     * @return 是否命中并停止了在途的流式对话
     */
    boolean stopStream(String requestId);
}
