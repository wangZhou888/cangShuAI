package com.cangshu.framework.security.service;

import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.system.service.ISysMenuService;
import com.cangshu.system.service.ISysRoleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

/**
 * 用户权限装载：角色标识与菜单权限字符。
 */
@Service
public class SysPermissionService {

    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private ISysMenuService menuService;

    /** 获取角色标识集合 */
    public Set<String> getRolePermission(SysUser user) {
        Set<String> roles = new HashSet<>();
        if (SecurityUtils.isAdmin(user.getUserId())) {
            roles.add("admin");
        } else {
            roles.addAll(roleService.selectRolePermissionByUserId(user.getUserId()));
        }
        return roles;
    }

    /** 获取菜单权限字符集合 */
    public Set<String> getMenuPermission(SysUser user) {
        if (SecurityUtils.isAdmin(user.getUserId())) {
            return new HashSet<>(Set.of("*:*:*"));
        }
        return new HashSet<>(menuService.selectMenuPermsByUserId(user.getUserId()));
    }
}