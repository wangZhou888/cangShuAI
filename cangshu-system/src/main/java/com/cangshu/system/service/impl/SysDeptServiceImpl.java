package com.cangshu.system.service.impl;

import com.cangshu.common.annotation.DataScope;
import com.cangshu.common.core.domain.entity.SysDept;
import com.cangshu.common.core.domain.entity.table.SysDeptTableDef;
import com.cangshu.common.core.domain.entity.table.SysUserTableDef;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.DataScopeUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysRoleDept;
import com.cangshu.system.domain.table.SysRoleDeptTableDef;
import com.cangshu.system.mapper.SysDeptMapper;
import com.cangshu.system.mapper.SysRoleDeptMapper;
import com.cangshu.system.mapper.SysUserMapper;
import com.cangshu.system.service.ISysDeptService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 部门业务实现。
 */
@Service
public class SysDeptServiceImpl implements ISysDeptService {

    private static final Long ROOT_PARENT_ID = 0L;

    @Autowired
    private SysDeptMapper deptMapper;

    @Autowired
    private SysRoleDeptMapper roleDeptMapper;

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private ApplicationContext applicationContext;

    @Override
    @DataScope
    public List<SysDept> selectDeptList(SysDept dept) {
        QueryWrapper query = buildQuery(dept);
        QueryCondition scope = DataScopeUtils.deptInCondition(SysDeptTableDef.SYS_DEPT.DEPT_ID, dept);
        if (scope != null) {
            query.and(scope);
        }
        query.orderBy(SysDeptTableDef.SYS_DEPT.PARENT_ID, true);
        query.orderBy(SysDeptTableDef.SYS_DEPT.ORDER_NUM, true);
        return deptMapper.selectListByQuery(query);
    }

    @Override
    public List<SysDept> selectDeptListAll(SysDept dept) {
        QueryWrapper query = buildQuery(dept);
        query.orderBy(SysDeptTableDef.SYS_DEPT.PARENT_ID, true);
        query.orderBy(SysDeptTableDef.SYS_DEPT.ORDER_NUM, true);
        return deptMapper.selectListByQuery(query);
    }

    @Override
    public SysDept selectDeptById(Long deptId) {
        return deptMapper.selectOneById(deptId);
    }

    @Override
    public boolean insertDept(SysDept dept) {
        SysDept parent = deptMapper.selectOneById(dept.getParentId());
        if (!ROOT_PARENT_ID.equals(dept.getParentId())) {
            if (parent == null) {
                throw new ServiceException("父部门不存在");
            }
            if ("1".equals(parent.getStatus())) {
                throw new ServiceException("父部门停用，不允许新增");
            }
            dept.setAncestors(parent.getAncestors() + "," + dept.getParentId());
        } else {
            dept.setAncestors(String.valueOf(ROOT_PARENT_ID));
        }
        if (!checkDeptNameUnique(dept)) {
            throw new ServiceException("新增部门'" + dept.getDeptName() + "'失败，部门名称已存在");
        }
        AuditUtils.fillCreate(dept);
        return deptMapper.insertSelective(dept) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDept(SysDept dept) {
        SysDept oldDept = deptMapper.selectOneById(dept.getDeptId());
        if (oldDept == null) {
            throw new ServiceException("部门不存在");
        }
        if (!checkDeptNameUnique(dept)) {
            throw new ServiceException("修改部门'" + dept.getDeptName() + "'失败，部门名称已存在");
        }
        if (!ROOT_PARENT_ID.equals(dept.getParentId())) {
            SysDept newParent = deptMapper.selectOneById(dept.getParentId());
            if (newParent == null) {
                throw new ServiceException("父部门不存在");
            }
            if (("," + newParent.getAncestors() + ",").contains("," + dept.getDeptId() + ",")) {
                throw new ServiceException("不能将部门移动到自己的下级部门");
            }
            String newAncestors = newParent.getAncestors() + "," + newParent.getDeptId();
            dept.setAncestors(newAncestors);
            updateChildrenAncestors(dept.getDeptId(), oldDept.getAncestors(), newAncestors);
        } else {
            dept.setAncestors(String.valueOf(ROOT_PARENT_ID));
            updateChildrenAncestors(dept.getDeptId(), oldDept.getAncestors(), String.valueOf(ROOT_PARENT_ID));
        }
        AuditUtils.fillUpdate(dept);
        return deptMapper.update(dept, true) > 0;
    }

    /** 父部门变更时同步更新子孙部门的 ancestors 前缀 */
    private void updateChildrenAncestors(Long deptId, String oldAncestors, String newAncestors) {
        if (StringUtils.isBlank(oldAncestors)) {
            return;
        }
        List<SysDept> children = deptMapper.selectListByQuery(
                QueryWrapper.create().where("find_in_set(" + deptId + ", ancestors)"));
        for (SysDept child : children) {
            String ancestors = child.getAncestors();
            if (ancestors != null && ancestors.startsWith(oldAncestors)) {
                SysDept update = new SysDept();
                update.setDeptId(child.getDeptId());
                update.setAncestors(ancestors.replaceFirst(java.util.regex.Pattern.quote(oldAncestors), newAncestors));
                deptMapper.update(update, true);
            }
        }
    }

    @Override
    public boolean deleteDeptById(Long deptId) {
        if (hasChildByDeptId(deptId)) {
            throw new ServiceException("存在下级部门，不允许删除");
        }
        if (checkDeptExistUser(deptId)) {
            throw new ServiceException("部门存在用户，不允许删除");
        }
        return deptMapper.deleteById(deptId) > 0;
    }

    @Override
    public boolean checkDeptNameUnique(SysDept dept) {
        SysDeptTableDef table = SysDeptTableDef.SYS_DEPT;
        QueryWrapper query = QueryWrapper.create()
                .where(table.DEPT_NAME.eq(dept.getDeptName()))
                .and(table.PARENT_ID.eq(dept.getParentId()));
        if (dept.getDeptId() != null) {
            query.and(table.DEPT_ID.ne(dept.getDeptId()));
        }
        return deptMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public boolean hasChildByDeptId(Long deptId) {
        return deptMapper.selectCountByQuery(
                QueryWrapper.create().where(SysDeptTableDef.SYS_DEPT.PARENT_ID.eq(deptId))) > 0;
    }

    @Override
    public boolean checkDeptExistUser(Long deptId) {
        return userMapper.selectCountByQuery(
                QueryWrapper.create().where(SysUserTableDef.SYS_USER.DEPT_ID.eq(deptId))) > 0;
    }

    @Override
    public void checkDeptDataScope(Long deptId) {
        if (SecurityUtils.isAdmin()) {
            return;
        }
        SysDept query = new SysDept();
        query.setDeptId(deptId);
        // 通过 AOP 代理调用，触发 @DataScope 数据权限
        List<SysDept> depts = applicationContext.getBean(ISysDeptService.class).selectDeptList(query);
        if (depts.isEmpty()) {
            throw new ServiceException("没有权限访问部门数据");
        }
    }

    @Override
    public List<Long> selectDeptIdsByRoleId(Long roleId) {
        List<SysRoleDept> list = roleDeptMapper.selectListByQuery(
                QueryWrapper.create().where(SysRoleDeptTableDef.SYS_ROLE_DEPT.ROLE_ID.eq(roleId)));
        return list.stream().map(SysRoleDept::getDeptId).toList();
    }

    @Override
    public List<Long> selectChildDeptIds(Long deptId) {
        return deptMapper.selectListByQuery(QueryWrapper.create()
                        .select(SysDeptTableDef.SYS_DEPT.DEPT_ID)
                        .from(SysDeptTableDef.SYS_DEPT)
                        .where("find_in_set(?, ancestors)", deptId))
                .stream().map(SysDept::getDeptId).toList();
    }

    private QueryWrapper buildQuery(SysDept dept) {
        SysDeptTableDef table = SysDeptTableDef.SYS_DEPT;
        return QueryWrapper.create()
                .where(table.DEPT_ID.eq(dept.getDeptId()).when(dept.getDeptId() != null))
                .and(table.DEPT_NAME.like(dept.getDeptName()).when(StringUtils.isNotBlank(dept.getDeptName())))
                .and(table.STATUS.eq(dept.getStatus()).when(StringUtils.isNotBlank(dept.getStatus())));
    }
}