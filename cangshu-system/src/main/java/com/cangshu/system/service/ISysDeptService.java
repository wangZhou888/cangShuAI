package com.cangshu.system.service;

import com.cangshu.common.core.domain.entity.SysDept;

import java.util.List;

/**
 * 部门业务接口。
 */
public interface ISysDeptService {

    /** 部门列表（含数据权限过滤） */
    List<SysDept> selectDeptList(SysDept dept);

    /** 部门列表（不含数据权限，用于选择树） */
    List<SysDept> selectDeptListAll(SysDept dept);

    SysDept selectDeptById(Long deptId);

    boolean insertDept(SysDept dept);

    boolean updateDept(SysDept dept);

    boolean deleteDeptById(Long deptId);

    boolean checkDeptNameUnique(SysDept dept);

    boolean hasChildByDeptId(Long deptId);

    boolean checkDeptExistUser(Long deptId);

    void checkDeptDataScope(Long deptId);

    /** 角色数据权限选择时使用：角色已关联的部门ID */
    List<Long> selectDeptIdsByRoleId(Long roleId);

    /** 查询该部门的全部下级部门ID（不含自身，数据权限"本部门及以下"用） */
    List<Long> selectChildDeptIds(Long deptId);
}