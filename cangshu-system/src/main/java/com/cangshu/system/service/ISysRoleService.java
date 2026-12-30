package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.entity.SysRole;
import com.cangshu.common.core.domain.entity.SysUser;
import com.mybatisflex.core.paginate.Page;

import java.util.List;
import java.util.Set;

/**
 * 角色业务接口。
 */
public interface ISysRoleService {

    Page<SysRole> selectRolePage(SysRole role, PageQuery pageQuery);

    List<SysRole> selectRoleList(SysRole role);

    /** 查询全部角色，并用 flag 标记用户是否已拥有（分配角色回显用） */
    List<SysRole> selectRolesByUserId(Long userId);

    /** 查询用户实际拥有的角色（含数据范围，数据权限过滤用） */
    List<SysRole> selectRolesByUser(Long userId);

    /** 查询用户拥有的角色权限字符集合（权限校验用） */
    Set<String> selectRolePermissionByUserId(Long userId);

    SysRole selectRoleById(Long roleId);

    boolean insertRole(SysRole role);

    boolean updateRole(SysRole role);

    boolean updateRoleStatus(Long roleId, String status);

    boolean updateDataScope(SysRole role);

    boolean deleteRoleByIds(Long[] roleIds);

    boolean checkRoleNameUnique(SysRole role);

    boolean checkRoleKeyUnique(SysRole role);

    void checkRoleAllowed(SysRole role);

    void checkRoleDataScope(Long roleId);

    int countUserRoleByRoleId(Long roleId);

    /** 取消用户授权 */
    boolean cancelAuthUser(Long roleId, Long userId);

    boolean cancelAuthUserAll(Long roleId, Long[] userIds);

    /** 角色已分配的菜单ID集合 */
    List<Long> selectRoleMenuIds(Long roleId);

    /** 角色数据权限关联的部门ID集合 */
    List<Long> selectRoleDeptIds(Long roleId);
}