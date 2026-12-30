package com.cangshu.common.core.domain.entity;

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
import java.util.ArrayList;
import java.util.List;

/**
 * 菜单实体 sys_menu。
 */
@Getter
@Setter
@Schema(description = "菜单信息")
@Table(value = "sys_menu", mapperGenerateEnable = false)
public class SysMenu extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "菜单ID")
    private Long menuId;

    @NotBlank(message = "菜单名称不能为空")
    @Size(max = 50, message = "菜单名称长度不能超过50个字符")
    @Schema(description = "菜单名称")
    private String menuName;

    /** 父菜单ID */
    @Schema(description = "父菜单ID")
    private Long parentId;

    @NotNull(message = "显示顺序不能为空")
    @Schema(description = "显示顺序")
    private Integer orderNum;

    /** 路由地址 */
    @Size(max = 200, message = "路由地址长度不能超过200个字符")
    @Schema(description = "路由地址")
    private String path;

    /** 组件路径 */
    @Size(max = 255, message = "组件路径长度不能超过255个字符")
    @Schema(description = "组件路径")
    private String component;

    /** 路由参数 */
    @Schema(description = "路由参数")
    private String query;

    /** 路由名称（Vue3 需保持唯一） */
    @Schema(description = "路由名称")
    private String routeName;

    /** 是否外链（0 是 / 1 否） */
    @Schema(description = "是否外链（0是 1否）")
    private String isFrame;

    /** 是否缓存（0 缓存 / 1 不缓存） */
    @Schema(description = "是否缓存（0缓存 1不缓存）")
    private String isCache;

    /** 菜单类型（M 目录 / C 菜单 / F 按钮） */
    @NotBlank(message = "菜单类型不能为空")
    @Schema(description = "菜单类型（M目录 C菜单 F按钮）")
    private String menuType;

    /** 显示状态（0 显示 / 1 隐藏） */
    @Schema(description = "显示状态（0显示 1隐藏）")
    private String visible;

    /** 菜单状态（0 正常 / 1 停用） */
    @Schema(description = "菜单状态（0正常 1停用）")
    private String status;

    /** 权限标识 */
    @Size(max = 100, message = "权限标识长度不能超过100个字符")
    @Schema(description = "权限标识")
    private String perms;

    /** 菜单图标 */
    @Size(max = 100, message = "菜单图标长度不能超过100个字符")
    @Schema(description = "菜单图标")
    private String icon;

    /** 子菜单（非表字段） */
    @Schema(description = "子菜单")
    @Column(ignore = true)
    private List<SysMenu> children = new ArrayList<>();
}