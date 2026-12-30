package com.cangshu.ai.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI网关对话响应DTO。
 */
@Getter
@Setter
@Schema(description = "AI网关对话响应")
public class GatewayChatResponse implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 链路traceId（与 ai_call_log.request_id 对应） */
    @Schema(description = "链路traceId")
    private String requestId;

    /** 会话ID（多轮记忆标识，下一轮请求原样回传） */
    @Schema(description = "会话ID（下一轮请求原样回传以携带历史记忆）")
    private String conversationId;

    /** 实际使用的引擎 */
    @Schema(description = "实际使用的引擎（langchain4j）")
    private String engine;

    /** 厂商编码 */
    @Schema(description = "厂商编码")
    private String vendorCode;

    /** 模型编码 */
    @Schema(description = "模型编码")
    private String modelCode;

    /** 模型生成的文本内容 */
    @Schema(description = "模型生成的文本内容")
    private String content;

    /** 模型本轮的思考过程（模型未思考时为空） */
    @Schema(description = "模型思考过程（未思考时为空）")
    private String reasoning;

    /** 输入token */
    @Schema(description = "输入token")
    private Integer promptTokens;

    /** 输出token */
    @Schema(description = "输出token")
    private Integer completionTokens;

    /** 总token */
    @Schema(description = "总token")
    private Integer totalTokens;

    /** 耗时ms */
    @Schema(description = "耗时ms")
    private Integer costTime;
}
