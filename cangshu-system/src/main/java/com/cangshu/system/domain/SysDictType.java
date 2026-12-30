package com.cangshu.system.domain;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 字典类型实体 sys_dict_type。
 */
@Getter
@Setter
@Schema(description = "字典类型")
@Table(value = "sys_dict_type", mapperGenerateEnable = false)
public class SysDictType extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "字典主键")
    private Long dictId;

    @Excel(name = "字典名称", sort = 1)
    @NotBlank(message = "字典名称不能为空")
    @Size(max = 100, message = "字典类型名称长度不能超过100个字符")
    @Schema(description = "字典名称")
    private String dictName;

    @Excel(name = "字典类型", sort = 2)
    @NotBlank(message = "字典类型不能为空")
    @Size(max = 100, message = "字典类型类型长度不能超过100个字符")
    @Pattern(regexp = "^[a-z][a-z0-9_]*$", message = "字典类型必须以字母开头，只能包含小写字母、数字和下划线")
    @Schema(description = "字典类型标识")
    private String dictType;

    @Excel(name = "状态", readConverterExp = "0=正常,1=停用")
    @Schema(description = "状态（0正常 1停用）")
    private String status;
}