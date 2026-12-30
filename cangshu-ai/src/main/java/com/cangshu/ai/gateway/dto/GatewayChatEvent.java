package com.cangshu.ai.gateway.dto;

import com.cangshu.ai.gateway.engine.EngineChatChunk;
import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI网关流式调用事件（SSE 逐条下发）。
 *
 * @param requestId        链路traceId（与 ai_call_log.request_id 对应）
 * @param engine           实际使用的引擎
 * @param vendorCode       厂商编码
 * @param modelCode        模型编码
 * @param delta            增量文本（done/heartbeat 事件为 null）
 * @param thinking         增量思考过程（非思考帧为 null；与 delta 同时为 null 表示这是一帧无内容事件）
 * @param thinkingRound    思考所属模型轮次（从 0 起，前端据此分段；非思考帧为 null）
 * @param promptTokens     输入token（仅 done 事件携带）
 * @param completionTokens 输出token（仅 done 事件携带）
 * @param totalTokens      总token（仅 done 事件携带）
 * @param costTime         累计耗时ms（仅 done 事件携带）
 * @param done             是否为末尾汇总事件
 * @param heartbeat        是否为保活心跳帧（前端应忽略，仅用于维持连接不被代理判定超时）
 * @param truncated        done 事件专用：模型疑似未输出完整即停止（自动续写也未能补全），前端提示用户可回复「继续」
 */
@Schema(description = "AI网关流式事件")
public record GatewayChatEvent(String requestId,
                               String conversationId,
                               String engine,
                               String vendorCode,
                               String modelCode,
                               String delta,
                               String thinking,
                               Integer thinkingRound,
                               Integer promptTokens,
                               Integer completionTokens,
                               Integer totalTokens,
                               Integer costTime,
                               boolean done,
                               boolean heartbeat,
                               boolean truncated) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 内容增量事件：正文与思考过程共用一帧通道下发，二者至多一个非空 */
    public static GatewayChatEvent ofChunk(String requestId, String conversationId, String engine,
                                           String vendorCode, String modelCode, EngineChatChunk chunk) {
        return new GatewayChatEvent(requestId, conversationId, engine, vendorCode, modelCode,
                chunk.delta(), chunk.thinking(), chunk.thinkingRound(), null, null, null, null, false, false, false);
    }

    /** 末尾汇总事件（会话ID + token 用量 + 耗时 + 截断标记） */
    public static GatewayChatEvent ofDone(String requestId, String conversationId, String engine,
                                          String vendorCode, String modelCode,
                                          EngineChatChunk chunk, int costTime) {
        return new GatewayChatEvent(requestId, conversationId, engine, vendorCode, modelCode,
                null, null, null, chunk.promptTokens(), chunk.completionTokens(), chunk.totalTokens(),
                costTime, true, false, chunk.truncated());
    }

    /** 软性提示事件：以增量文本形式下发用户可读的友好文案（非技术错误），正常收尾不触发前端错误态 */
    public static GatewayChatEvent ofNotice(String requestId, String conversationId, String engine,
                                            String vendorCode, String modelCode, String text) {
        return new GatewayChatEvent(requestId, conversationId, engine, vendorCode, modelCode,
                text, null, null, null, null, null, null, false, false, false);
    }

    /** 保活心跳帧：无内容，仅让连接持续有数据流动，避免长耗时被中间代理/浏览器判定超时 */
    public static GatewayChatEvent ofHeartbeat(String requestId, String conversationId, String engine,
                                               String vendorCode, String modelCode) {
        return new GatewayChatEvent(requestId, conversationId, engine, vendorCode, modelCode,
                null, null, null, null, null, null, null, false, true, false);
    }
}
