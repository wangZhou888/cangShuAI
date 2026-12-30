package com.cangshu.system.domain;

import com.mybatisflex.annotation.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色与菜单关联 sys_role_menu（联合主键，不做单主键映射）。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(value = "sys_role_menu", mapperGenerateEnable = false)
public class SysRoleMenu implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long roleId;

    private Long menuId;
}