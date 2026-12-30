package com.cangshu.system.service;

import com.cangshu.common.core.domain.entity.SysMenu;

import java.util.List;
import java.util.Set;

/**
 * 菜单业务接口。
 */
public interface ISysMenuService {

    /** 菜单列表（管理界面，userId 为空则查全部） */
    List<SysMenu> selectMenuList(SysMenu menu, Long userId);

    /** 菜单列表树（管理界面：目录/菜单/按钮全部类型，按父子关系组装为树结构） */
    List<SysMenu> selectMenuTree(SysMenu menu, Long userId);

    /** 根据用户查询菜单权限标识 */
    Set<String> selectMenuPermsByUserId(Long userId);

    /** 根据角色查询菜单权限标识 */
    Set<String> selectMenuPermsByRoleId(Long roleId);

    /** 查询用户菜单树（用于前端动态路由） */
    List<SysMenu> selectMenuTreeByUserId(Long userId);

    /** 查询全部菜单树（用于前端动态路由，超级管理员） */
    List<SysMenu> selectMenuTreeAll();

    /** 角色已勾选的菜单ID（父子联动处理） */
    List<Long> selectMenuListByRoleId(Long roleId);

    SysMenu selectMenuById(Long menuId);

    boolean hasChildByMenuId(Long menuId);

    boolean insertMenu(SysMenu menu);

    boolean updateMenu(SysMenu menu);

    boolean deleteMenuById(Long menuId);

    boolean checkMenuNameUnique(SysMenu menu);

    /** 根据用户查询权限（菜单 + 按钮） */
    List<SysMenu> selectMenuListByUserId(SysMenu menu, Long userId);
}