package com.cangshu.ai.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * AI网关流式对话停止请求DTO。
 * 仅取消服务端生成并把已输出部分落库；关闭浏览器/断开连接不属于停止，服务端会继续生成完。
 */
@Getter
@Setter
@Schema(description = "AI网关流式对话停止请求")
public class GatewayChatStopRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 发起流式对话时客户端传入的链路ID（GatewayChatRequest.requestId） */
    @NotBlank(message = "请求ID不能为空")
    @Pattern(regexp = "^[a-zA-Z0-9_-]{1,64}$", message = "请求ID仅允许字母、数字、下划线与短横线")
    @Schema(description = "流式对话的链路ID（发送时由客户端生成并传入）")
    private String requestId;
}
