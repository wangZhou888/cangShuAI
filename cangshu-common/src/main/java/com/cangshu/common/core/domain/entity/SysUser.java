package com.cangshu.common.core.domain.entity;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.constant.Constants;
import com.cangshu.common.core.domain.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.mybatisflex.annotation.Column;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户实体 sys_user。
 */
@Getter
@Setter
@Schema(description = "用户信息")
@Table(value = "sys_user", mapperGenerateEnable = false)
public class SysUser extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "用户ID")
    private Long userId;

    /** 部门ID */
    @Schema(description = "部门ID")
    private Long deptId;

    @Excel(name = "用户账号", sort = 1)
    @NotBlank(message = "用户账号不能为空")
    @Size(max = 30, message = "用户账号长度不能超过30个字符")
    @Schema(description = "用户账号")
    private String userName;

    @Excel(name = "用户昵称", sort = 2)
    @Size(max = 30, message = "用户昵称长度不能超过30个字符")
    @Schema(description = "用户昵称")
    private String nickName;

    @Excel(name = "邮箱", sort = 4, width = 24)
    @Email(message = "邮箱格式不正确")
    @Size(max = 50, message = "邮箱长度不能超过50个字符")
    @Schema(description = "邮箱")
    private String email;

    @Excel(name = "手机号码", sort = 5, width = 16)
    @Size(max = 11, message = "手机号码长度不能超过11个字符")
    @Schema(description = "手机号码")
    private String phonenumber;

    @Excel(name = "性别", sort = 3, readConverterExp = "0=男,1=女,2=未知")
    @Schema(description = "性别（0男 1女 2未知）")
    private String sex;

    /** 头像地址 */
    @Schema(description = "头像地址")
    private String avatar;

    /** 密码（BCrypt） */
    @Schema(description = "密码（仅写入，不回显）", accessMode = Schema.AccessMode.WRITE_ONLY)
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    @Excel(name = "帐号状态", readConverterExp = "0=正常,1=停用")
    @Schema(description = "帐号状态（0正常 1停用）")
    private String status;

    /** 删除标志（0 存在 / 2 删除） */
    @Schema(hidden = true)
    @Column(isLogicDelete = true)
    private String delFlag;

    @Excel(name = "最后登录IP", sort = 6)
    @Schema(description = "最后登录IP")
    private String loginIp;

    @Excel(name = "最后登录时间", sort = 7, dateFormat = "yyyy-MM-dd HH:mm:ss", width = 22)
    @Schema(description = "最后登录时间")
    private LocalDateTime loginDate;

    /** 部门名称（列表展示用，非表字段） */
    @Schema(description = "部门名称（列表展示用）")
    @Column(ignore = true)
    private String deptName;

    /** 部门对象（编辑回显，非表字段） */
    @Schema(description = "部门对象（编辑回显）")
    @Column(ignore = true)
    private SysDept dept;

    /** 角色列表（非表字段） */
    @Schema(description = "角色列表")
    @Column(ignore = true)
    private List<SysRole> roles;

    /** 角色ID组（非表字段） */
    @Schema(description = "角色ID组")
    @Column(ignore = true)
    private Long[] roleIds;

    /** 岗位ID组（非表字段） */
    @Schema(description = "岗位ID组")
    @Column(ignore = true)
    private Long[] postIds;

    /** 查询用的角色ID（非表字段） */
    @Schema(description = "查询用的角色ID")
    @Column(ignore = true)
    private Long roleId;

    @JsonIgnore
    public boolean isAdmin() {
        return userId != null && Constants.ADMIN_USER_ID.equals(userId);
    }
}