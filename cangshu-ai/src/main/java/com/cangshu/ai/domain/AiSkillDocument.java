package com.cangshu.ai.domain;

import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * AI技能知识库文档实体 ai_skill_document。
 * 一个 rag 技能可挂多份文档；文档是逻辑管理单位，实际检索粒度是其分块（ai_skill_chunk）。
 * 删除为物理删除（分块连带清除），不做逻辑删除。
 */
@Getter
@Setter
@Schema(description = "AI技能知识库文档")
@Table(value = "ai_skill_document", mapperGenerateEnable = false)
public class AiSkillDocument extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属技能ID */
    @Schema(description = "归属技能ID")
    private Long skillId;

    /** 归属用户ID（冗余自技能，服务端填充，检索/删除按它隔离） */
    @Schema(description = "归属用户ID（服务端自动填充）", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;

    /** 文档名称（同一技能内唯一） */
    @NotBlank(message = "文档名称不能为空")
    @Size(max = 128, message = "文档名称长度不能超过128个字符")
    @Schema(description = "文档名称")
    private String docName;

    /** 原件保存地址（/profile/... 静态映射，可直接下载） */
    @Schema(description = "原件保存地址")
    private String filePath;

    /** 文件类型（小写扩展名：txt/md/markdown/pdf/docx） */
    @Schema(description = "文件类型（扩展名）")
    private String fileType;

    /** 原件字节数 */
    @Schema(description = "原件大小（字节）")
    private Long fileSize;

    /** 分块数量 */
    @Schema(description = "分块数量")
    private Integer chunkCount;

    /** 原文字符数 */
    @Schema(description = "原文字符数")
    private Integer charCount;
}
