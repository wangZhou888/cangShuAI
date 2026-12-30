package com.cangshu.ai.domain;

import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI技能知识库分块实体 ai_skill_chunk。
 * 向量以 JSON 数组串存 MySQL（embedding 列），检索时加载进内存做余弦相似度，
 * 不引入额外向量基础设施；单技能分块数有配额上限，内存占用可控。
 */
@Getter
@Setter
@Schema(description = "AI技能知识库分块")
@Table(value = "ai_skill_chunk", mapperGenerateEnable = false)
public class AiSkillChunk implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属文档ID */
    @Schema(description = "归属文档ID")
    private Long docId;

    /** 归属技能ID（冗余，按技能整体加载检索用） */
    @Schema(description = "归属技能ID")
    private Long skillId;

    /** 归属用户ID（冗余自技能，服务端填充） */
    @Schema(description = "归属用户ID（服务端自动填充）", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;

    /** 块序号（文档内从0起） */
    @Schema(description = "块序号")
    private Integer chunkIndex;

    /** 分块原文 */
    @Schema(description = "分块原文")
    private String content;

    /** 向量（JSON 数组串，维度由 embedding 模型决定） */
    @Schema(description = "向量JSON数组")
    private String embedding;

    /** 创建时间 */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
}
