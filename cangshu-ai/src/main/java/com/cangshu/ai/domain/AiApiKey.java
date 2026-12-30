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
import java.time.LocalDateTime;

/**
 * 用户API Key密钥实体 ai_api_key。
 */
@Getter
@Setter
@Schema(description = "用户API密钥")
@Table(value = "ai_api_key", mapperGenerateEnable = false)
public class AiApiKey extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 归属用户ID（服务端从登录上下文获取，前端无需传递） */
    @Excel(name = "归属用户")
    @Schema(description = "归属用户ID（服务端自动填充，前端无需传递）", accessMode = Schema.AccessMode.READ_ONLY)
    private Long userId;

    /** 所属厂商ID */
    @Excel(name = "所属厂商")
    @NotNull(message = "所属厂商不能为空")
    @Schema(description = "所属厂商ID")
    private Long vendorId;

    /** 绑定指定模型ID */
    @Schema(description = "绑定指定模型ID")
    private Long bindModelId;

    /** 密钥别名 */
    @Excel(name = "密钥别名")
    @NotBlank(message = "密钥别名不能为空")
    @Size(max = 128, message = "密钥别名长度不能超过128个字符")
    @Schema(description = "密钥别名")
    private String keyAlias;

    /** AES加密后的APIKEY密文（新增必填；编辑传明文，留空表示不变更，入库前由 service 加密） */
    @Schema(description = "API Key 明文（新增必填，编辑留空则不变更；服务端 AES 加密后入库，回显与列表均不返回）")
    private String keyValue;

    /** 负载权重 */
    @Excel(name = "负载权重")
    @Schema(description = "负载权重")
    private Integer weight;

    /** 每秒最大请求速率 */
    @Excel(name = "最大速率")
    @Schema(description = "每秒最大请求速率")
    private Integer maxRate;

    /** 失败多少次触发熔断 */
    @Schema(description = "失败多少次触发熔断")
    private Integer failThreshold;

    /** 熔断冷却秒数 */
    @Schema(description = "熔断冷却秒数")
    private Integer failTimeout;

    /** 密钥过期时间 */
    @Excel(name = "过期时间", dateFormat = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "密钥过期时间")
    private LocalDateTime expireTime;

    /** 状态（0停用 1正常 2熔断禁用） */
    @Excel(name = "状态", readConverterExp = "0=停用,1=正常,2=熔断禁用")
    @Schema(description = "状态（0停用 1正常 2熔断禁用）")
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
