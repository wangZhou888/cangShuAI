package com.cangshu.ai.domain;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * AI会话消息实体 ai_message。user/assistant 逐条落库，
 * 既是前端回看的全量历史，也是 Redis 工作记忆过期后的重建来源。
 */
@Getter
@Setter
@Schema(description = "AI会话消息")
@Table(value = "ai_message", mapperGenerateEnable = false)
public class AiMessage extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属用户ID */
    @Schema(description = "归属用户ID（服务端自动填充）", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;

    /** 会话ID */
    @Schema(description = "会话ID")
    private String conversationId;

    /** 消息角色（system/user/assistant/tool） */
    @Excel(name = "角色")
    @Schema(description = "消息角色（system/user/assistant/tool）")
    private String msgRole;

    /** 消息内容 */
    @Schema(description = "消息内容")
    private String content;

    /**
     * 思考过程（仅 assistant 消息）。
     * 只用于会话回看：重建历史窗口时不读这一列，思考不会回灌给模型——
     * 一是白烧 token，二是多数厂商把上一轮 reasoning 再发回去会直接报 400。
     */
    @Schema(description = "思考过程（仅助手消息，不回灌模型）")
    private String reasoning;

    /** 图片地址列表（JSON 数组串，仅 user 消息；网关按地址读本地文件转 base64 发给多模态模型） */
    @Schema(description = "图片地址列表（JSON数组串，仅用户消息）")
    private String images;

    /** 产生该消息的模型ID */
    @Schema(description = "模型ID")
    private Long modelId;

    /** 产生该消息的引擎 */
    @Schema(description = "引擎（langchain4j）")
    private String engine;

    /** 链路traceId */
    @Excel(name = "链路ID")
    @Schema(description = "链路traceId（对应 ai_call_log.request_id）")
    private String requestId;

    /** 输入token */
    @Schema(description = "输入token")
    private Integer promptTokens;

    /** 输出token */
    @Schema(description = "输出token")
    private Integer completionTokens;

    /** 总token */
    @Schema(description = "总token")
    private Integer totalTokens;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;
}
