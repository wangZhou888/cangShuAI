package com.cangshu.ai.domain;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Column;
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
 * AI用户技能实体 ai_skill。
 * 技能=用户自维护的系统提示词模板，对话时选择后由网关做注入隔离再生效；
 * 归属隔离：所有读写均以 user_id 限定为当前登录人，任何接口都不能操作他人技能。
 */
@Getter
@Setter
@Schema(description = "AI用户技能")
@Table(value = "ai_skill", mapperGenerateEnable = false)
public class AiSkill extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 技能内容长度上限：与网关请求 systemPrompt 的 8192 上限对齐，防超长提示词撑爆上下文 */
    public static final int CONTENT_MAX_LENGTH = 8192;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属用户ID（服务端从登录上下文获取，客户端不可指定） */
    @Schema(description = "归属用户ID（服务端自动填充）", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;

    /** 技能名称 */
    @Excel(name = "技能名称")
    @NotBlank(message = "技能名称不能为空")
    @Size(max = 64, message = "技能名称长度不能超过64个字符")
    @Schema(description = "技能名称")
    private String skillName;

    /** 技能描述（一句话说明用途，对话页下拉展示用） */
    @Excel(name = "技能描述")
    @Size(max = 500, message = "技能描述长度不能超过500个字符")
    @Schema(description = "技能描述")
    private String description;

    /** 技能类型（prompt纯提示词 / rag知识库检索增强） */
    @Excel(name = "技能类型")
    @Size(max = 16, message = "技能类型长度不能超过16个字符")
    @Schema(description = "技能类型（prompt/rag）")
    private String skillType;

    /** 技能内容（系统提示词模板，落库与生效前均做控制字符清洗） */
    @Size(max = CONTENT_MAX_LENGTH, message = "技能内容长度不能超过8192个字符")
    @Schema(description = "技能内容（系统提示词模板）")
    private String content;

    /** 状态（0停用 1正常） */
    @Excel(name = "状态", readConverterExp = "0=停用,1=正常")
    @Schema(description = "状态（0停用 1正常）")
    private String status;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;
}
