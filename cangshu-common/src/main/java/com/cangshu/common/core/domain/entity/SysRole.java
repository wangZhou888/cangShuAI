package com.cangshu.common.core.domain.entity;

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

/**
 * 角色实体 sys_role。
 */
@Getter
@Setter
@Schema(description = "角色信息")
@Table(value = "sys_role", mapperGenerateEnable = false)
public class SysRole extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "角色ID")
    private Long roleId;

    @Excel(name = "角色名称")
    @NotBlank(message = "角色名称不能为空")
    @Size(max = 30, message = "角色名称长度不能超过30个字符")
    @Schema(description = "角色名称")
    private String roleName;

    @Excel(name = "权限字符")
    @NotBlank(message = "权限字符不能为空")
    @Size(max = 100, message = "权限字符长度不能超过100个字符")
    @Schema(description = "权限字符")
    private String roleKey;

    @Excel(name = "显示顺序")
    @NotNull(message = "显示顺序不能为空")
    @Schema(description = "显示顺序")
    private Integer roleSort;

    /** 数据范围（1 全部 / 2 自定义 / 3 本部门 / 4 本部门及以下 / 5 仅本人） */
    @Schema(description = "数据范围（1全部 2自定义 3本部门 4本部门及以下 5仅本人）")
    private String dataScope;

    /** 菜单树选择项是否父子联动 */
    @Schema(description = "菜单树选择项是否父子联动")
    private Boolean menuCheckStrictly;

    /** 部门树选择项是否父子联动 */
    @Schema(description = "部门树选择项是否父子联动")
    private Boolean deptCheckStrictly;

    @Excel(name = "角色状态", readConverterExp = "0=正常,1=停用")
    @Schema(description = "角色状态（0正常 1停用）")
    private String status;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;

    /** 用户是否存在此角色标识（编辑用户时回显，非表字段） */
    @Schema(description = "用户是否存在此角色标识（回显用）")
    @Column(ignore = true)
    private String flag;

    /** 菜单组（非表字段） */
    @Schema(description = "菜单组")
    @Column(ignore = true)
    private Long[] menuIds;

    /** 部门组（数据权限，非表字段） */
    @Schema(description = "部门组（数据权限）")
    @Column(ignore = true)
    private Long[] deptIds;
}