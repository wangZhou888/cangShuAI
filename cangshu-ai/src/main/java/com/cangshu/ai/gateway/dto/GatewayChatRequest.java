package com.cangshu.ai.gateway.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * AI网关对话请求DTO。
 */
@Getter
@Setter
@Schema(description = "AI网关对话请求")
public class GatewayChatRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 目标模型ID（ai_model.id） */
    @NotNull(message = "目标模型不能为空")
    @Schema(description = "目标模型ID（ai_model.id）")
    private Long modelId;

    /** 会话ID：传入则携带该会话历史记忆继续多轮对话；留空由网关新建会话并在响应中返回 */
    @Size(max = 64, message = "会话ID长度不能超过64个字符")
    @Schema(description = "会话ID（留空则新建会话，响应/流式done事件中返回）")
    private String conversationId;

    /**
     * 客户端链路ID（可选）：前端每次发送随机生成，点「停止」时凭它调 /chat/stop 取消本次生成；
     * 留空或非法由服务端生成。关浏览器只是断开 SSE，服务端会继续生成完并落库，不走停止。
     */
    @Size(max = 64, message = "请求ID长度不能超过64个字符")
    @Pattern(regexp = "^[a-zA-Z0-9_-]{0,64}$", message = "请求ID仅允许字母、数字、下划线与短横线")
    @Schema(description = "客户端链路ID（可选，停止流式对话时用于定位本次生成）")
    private String requestId;

    /** 系统提示词（可选） */
    @Size(max = 8192, message = "系统提示词长度不能超过8192个字符")
    @Schema(description = "系统提示词（可选）")
    private String systemPrompt;

    /**
     * 本次对话选用的技能ID（ai_skill.id，可选）。
     * 服务端强制校验技能归属当前登录人且处于启用状态，通过后其内容经注入隔离拼入本轮系统提示词。
     */
    @Schema(description = "技能ID（可选，仅限本人创建的启用技能）")
    private Long skillId;

    /** 用户提示词 */
    @NotBlank(message = "用户提示词不能为空")
    @Schema(description = "用户提示词")
    private String prompt;

    /** 采样温度（留空取模型默认温度） */
    @Schema(description = "采样温度（留空取模型默认温度）")
    private Double temperature;

    /** 最大生成token（留空由模型默认） */
    @Schema(description = "最大生成token（留空由模型默认）")
    private Integer maxTokens;

    /**
     * 思考强度档位（留空则完全不下发该字段，交由模型自身默认）。
     * 各厂商取值并不互通（low/medium/high、minimal、none、auto…），网关不做映射，原样透传，
     * 由前端按模型厂商给出可选档位；不认识的厂商传了值也只会被对方拒绝或忽略，不影响不带该字段的默认路径。
     */
    @Size(max = 32, message = "思考档位长度不能超过32个字符")
    @Pattern(regexp = "^[a-zA-Z0-9_-]{0,32}$", message = "思考档位仅允许字母、数字、下划线与短横线")
    @Schema(description = "思考强度档位（留空不下发；厂商取值不一致，需按模型选择）")
    private String reasoningEffort;

    /** 调用引擎（langchain4j，留空取网关默认引擎） */
    @Size(max = 32, message = "引擎名称长度不能超过32个字符")
    @Schema(description = "调用引擎（langchain4j，留空取网关默认引擎）")
    private String engine;

    /**
     * 本次提问附带的图片地址（上传接口返回的 /profile/... 地址）。
     * 只有多模态模型可带图；网关会读本地文件转 base64 随文字一起发给模型，不会把这个地址交给模型。
     */
    @Size(max = 8, message = "单次最多携带8张图片")
    @Schema(description = "图片地址列表（上传接口返回的 /profile/... 地址，仅多模态模型可用）")
    private List<String> images;
}
