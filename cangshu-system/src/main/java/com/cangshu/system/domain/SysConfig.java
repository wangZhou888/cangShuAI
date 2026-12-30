package com.cangshu.system.domain;

import com.cangshu.common.annotation.Excel;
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
 * 参数配置实体 sys_config。
 */
@Getter
@Setter
@Schema(description = "参数配置")
@Table(value = "sys_config", mapperGenerateEnable = false)
public class SysConfig extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "参数主键")
    private Long configId;

    @Excel(name = "参数名称", sort = 1)
    @NotBlank(message = "参数名称不能为空")
    @Size(max = 100, message = "参数名称长度不能超过100个字符")
    @Schema(description = "参数名称")
    private String configName;

    @Excel(name = "参数键名", sort = 2)
    @NotBlank(message = "参数键名不能为空")
    @Size(max = 100, message = "参数键名长度不能超过100个字符")
    @Schema(description = "参数键名")
    private String configKey;

    @Excel(name = "参数键值", sort = 3)
    @NotBlank(message = "参数键值不能为空")
    @Size(max = 500, message = "参数键值长度不能超过500个字符")
    @Schema(description = "参数键值")
    private String configValue;

    @Excel(name = "系统内置", readConverterExp = "Y=是,N=否")
    @Schema(description = "系统内置（Y是 N否）")
    private String configType;
}