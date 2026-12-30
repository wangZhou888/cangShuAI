package com.cangshu.common.core.domain.entity;

import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

/**
 * 部门实体 sys_dept。
 */
@Getter
@Setter
@Schema(description = "部门信息")
@Table(value = "sys_dept", mapperGenerateEnable = false)
public class SysDept extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "部门ID")
    private Long deptId;

    /** 父部门ID */
    @Schema(description = "父部门ID")
    private Long parentId;

    /** 祖级列表（逗号分隔） */
    @Schema(description = "祖级列表（逗号分隔）")
    private String ancestors;

    @NotBlank(message = "部门名称不能为空")
    @Size(max = 30, message = "部门名称长度不能超过30个字符")
    @Schema(description = "部门名称")
    private String deptName;

    @NotNull(message = "显示顺序不能为空")
    @Schema(description = "显示顺序")
    private Integer orderNum;

    /** 负责人 */
    @Schema(description = "负责人")
    private String leader;

    /** 联系电话 */
    @Schema(description = "联系电话")
    @Size(max = 11, message = "联系电话长度不能超过11个字符")
    private String phone;

    /** 邮箱 */
    @Schema(description = "邮箱")
    @Email(message = "邮箱格式不正确")
    @Size(max = 50, message = "邮箱长度不能超过50个字符")
    private String email;

    /** 部门状态（0 正常 / 1 停用） */
    @Schema(description = "部门状态（0正常 1停用）")
    private String status;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;

    /** 父部门名称（列表展示用，非表字段） */
    @Schema(description = "父部门名称（列表展示用）")
    @Column(ignore = true)
    private String parentName;

    /** 子部门（非表字段） */
    @Schema(description = "子部门")
    @Column(ignore = true)
    private List<SysDept> children = new ArrayList<>();
}