package com.cangshu.ai.domain;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.math.BigDecimal;

/**
 * AI模型信息实体 ai_model。
 */
@Getter
@Setter
@Schema(description = "AI模型信息")
@Table(value = "ai_model", mapperGenerateEnable = false)
public class AiModel extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属厂商ID */
    @Excel(name = "归属厂商")
    @NotNull(message = "归属厂商不能为空")
    @Schema(description = "归属厂商ID")
    private Long vendorId;

    /** 模型对外名称 */
    @Excel(name = "模型名称")
    @NotBlank(message = "模型名称不能为空")
    @Size(max = 128, message = "模型名称长度不能超过128个字符")
    @Schema(description = "模型对外名称")
    private String modelName;

    /** 调用参数model值 */
    @Excel(name = "模型编码")
    @NotBlank(message = "模型编码不能为空")
    @Size(max = 128, message = "模型编码长度不能超过128个字符")
    @Schema(description = "调用参数model值")
    private String modelCode;

    /** 模型类型（chat/completion/reasoning/embedding/rerank/image/video/audio/tts/asr/multimodal/ocr/translation/moderation） */
    @Excel(name = "模型类型")
    @NotBlank(message = "模型类型不能为空")
    @Size(max = 32, message = "模型类型长度不能超过32个字符")
    @Schema(description = "模型类型（chat/completion/reasoning/embedding/rerank/image/video/audio/tts/asr/multimodal/ocr/translation/moderation）")
    private String modelType;

    /** 最大上下文token */
    @Excel(name = "最大上下文")
    @Schema(description = "最大上下文token")
    private Integer maxContextTokens;

    /** 默认温度 */
    @Excel(name = "默认温度")
    @Schema(description = "默认温度")
    private BigDecimal defaultTemperature;

    /** 状态（0停用 1正常） */
    @Excel(name = "状态", readConverterExp = "0=停用,1=正常")
    @Schema(description = "状态（0停用 1正常）")
    private String status;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;

    /** 厂商名称（关联展示用，非表字段） */
    @Schema(description = "厂商名称（展示用，非表字段）")
    @Column(ignore = true)
    private String vendorName;
}
