package com.cangshu.generator.domain;

import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.util.List;

/**
 * 代码生成业务表 gen_table。
 */
@Getter
@Setter
@Schema(description = "代码生成业务表")
@Table(value = "gen_table", mapperGenerateEnable = false)
public class GenTable extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键")
    private Long tableId;

    @NotBlank(message = "表名称不能为空")
    @Schema(description = "表名称")
    private String tableName;

    /** 表描述 */
    @Schema(description = "表描述")
    private String tableComment;

    /** 关联子表的表名 */
    @Schema(description = "关联子表的表名")
    private String subTableName;

    /** 子表关联的外键名 */
    @Schema(description = "子表关联的外键名")
    private String subTableFkName;

    /** 实体类名称 */
    @Schema(description = "实体类名称")
    private String className;

    /** 使用的模板（crud / tree / sub） */
    @Schema(description = "使用的模板（crud单表 tree树表 sub主子表）")
    private String tplCategory;

    /** 前端模板类型（element-ui） */
    @Schema(description = "前端模板类型")
    private String tplWebType;

    /** 生成包路径 */
    @Schema(description = "生成包路径")
    private String packageName;

    /** 生成模块名 */
    @Schema(description = "生成模块名")
    private String moduleName;

    /** 生成业务名 */
    @Schema(description = "生成业务名")
    private String businessName;

    /** 生成功能名 */
    @Schema(description = "生成功能名")
    private String functionName;

    /** 生成作者 */
    @Schema(description = "生成作者")
    private String functionAuthor;

    /** 生成代码方式（0 zip 压缩包 / 1 自定义路径） */
    @Schema(description = "生成代码方式（0zip压缩包 1自定义路径）")
    private String genType;

    /** 生成路径（预留） */
    @Schema(description = "生成路径（不填默认项目路径）")
    private String genPath;

    @Schema(description = "表字段信息")
    @Column(ignore = true)
    private List<GenTableColumn> columns;

    @Schema(description = "主键字段信息")
    @Column(ignore = true)
    private GenTableColumn pkColumn;
}