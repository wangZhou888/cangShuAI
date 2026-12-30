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
import java.time.LocalDateTime;

/**
 * AI会话实体 ai_conversation。会话归属用户，标题由首条提问截断生成。
 */
@Getter
@Setter
@Schema(description = "AI会话")
@Table(value = "ai_conversation", mapperGenerateEnable = false)
public class AiConversation extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属用户ID（服务端从登录上下文获取） */
    @Schema(description = "归属用户ID（服务端自动填充）", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;

    /** 会话ID（网关协议 conversationId，uuid） */
    @Excel(name = "会话ID")
    @Schema(description = "会话ID")
    private String conversationId;

    /** 会话标题（首条提问截断生成） */
    @Excel(name = "会话标题")
    @Schema(description = "会话标题")
    private String title;

    /** 最近使用模型ID */
    @Schema(description = "最近使用模型ID")
    private Long modelId;

    /** 最近活跃时间 */
    @Excel(name = "最近活跃", dateFormat = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "最近活跃时间")
    private LocalDateTime lastTime;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;

    /** 模型名称（关联展示用，非表字段） */
    @Schema(description = "模型名称（展示用，非表字段）")
    @Column(ignore = true)
    private String modelName;
}
