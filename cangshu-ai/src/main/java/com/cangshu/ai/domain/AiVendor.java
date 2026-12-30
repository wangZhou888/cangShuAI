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
 * AI大模型厂商实体 ai_vendor。
 */
@Getter
@Setter
@Schema(description = "AI大模型厂商")
@Table(value = "ai_vendor", mapperGenerateEnable = false)
public class AiVendor extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 厂商名称 */
    @Excel(name = "厂商名称")
    @NotBlank(message = "厂商名称不能为空")
    @Size(max = 64, message = "厂商名称长度不能超过64个字符")
    @Schema(description = "厂商名称")
    private String vendorName;

    /** 接口基础地址 */
    @Excel(name = "接口基础地址")
    @NotBlank(message = "接口基础地址不能为空")
    @Size(max = 255, message = "接口基础地址长度不能超过255个字符")
    @Schema(description = "接口基础地址")
    private String baseUrl;

    /** 厂商唯一编码 */
    @Excel(name = "厂商编码")
    @NotBlank(message = "厂商编码不能为空")
    @Size(max = 64, message = "厂商编码长度不能超过64个字符")
    @Schema(description = "厂商唯一编码")
    private String vendorCode;

    /** 支持类型（chat/embedding/image，多个以逗号分隔） */
    @Excel(name = "支持类型")
    @Schema(description = "支持类型（chat/embedding/image，多个以逗号分隔）")
    private String supportType;

    /** 状态（0停用 1正常） */
    @Excel(name = "状态", readConverterExp = "0=停用,1=正常")
    @Schema(description = "状态（0停用 1正常）")
    private String status;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;
}
