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
 * 字典数据实体 sys_dict_data。
 */
@Getter
@Setter
@Schema(description = "字典数据")
@Table(value = "sys_dict_data", mapperGenerateEnable = false)
public class SysDictData extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "字典编码")
    private Long dictCode;

    @Excel(name = "字典排序", sort = 1)
    @Schema(description = "字典排序")
    private Integer dictSort;

    @Excel(name = "字典标签", sort = 2)
    @NotBlank(message = "字典标签不能为空")
    @Size(max = 100, message = "字典标签长度不能超过100个字符")
    @Schema(description = "字典标签")
    private String dictLabel;

    @Excel(name = "字典键值", sort = 3)
    @NotBlank(message = "字典键值不能为空")
    @Size(max = 100, message = "字典键值长度不能超过100个字符")
    @Schema(description = "字典键值")
    private String dictValue;

    @Excel(name = "字典类型", sort = 4)
    @NotBlank(message = "字典类型不能为空")
    @Size(max = 100, message = "字典类型长度不能超过100个字符")
    @Schema(description = "字典类型")
    private String dictType;

    /** 样式属性（其他样式扩展） */
    @Schema(description = "样式属性（其他样式扩展）")
    private String cssClass;

    /** 表格回显样式 */
    @Schema(description = "表格回显样式")
    private String listClass;

    /** 是否默认（Y 是 / N 否） */
    @Schema(description = "是否默认（Y是 N否）")
    private String isDefault;

    @Excel(name = "状态", readConverterExp = "0=正常,1=停用")
    @Schema(description = "状态（0正常 1停用）")
    private String status;
}