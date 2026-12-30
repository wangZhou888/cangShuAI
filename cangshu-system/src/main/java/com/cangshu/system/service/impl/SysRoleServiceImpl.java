package com.cangshu.system.service.impl;

import com.cangshu.common.annotation.DataScope;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.entity.SysRole;
import com.cangshu.common.core.domain.entity.table.SysRoleTableDef;
import com.cangshu.common.core.domain.entity.table.SysUserTableDef;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.DataScopeUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysRoleDept;
import com.cangshu.system.domain.SysRoleMenu;
import com.cangshu.system.domain.SysUserRole;
import com.cangshu.system.domain.table.SysRoleDeptTableDef;
import com.cangshu.system.domain.table.SysRoleMenuTableDef;
import com.cangshu.system.domain.table.SysUserRoleTableDef;
import com.cangshu.system.mapper.SysRoleDeptMapper;
import com.cangshu.system.mapper.SysRoleMapper;
import com.cangshu.system.mapper.SysRoleMenuMapper;
import com.cangshu.system.mapper.SysUserRoleMapper;
import com.cangshu.system.service.ISysRoleService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色业务实现。
 */
@Service
public class SysRoleServiceImpl implements ISysRoleService {

    private static final Long ADMIN_ROLE_ID = 1L;

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysRoleMenuMapper roleMenuMapper;

    @Autowired
    private SysRoleDeptMapper roleDeptMapper;

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private ApplicationContext applicationContext;

    @Override
    @DataScope
    public Page<SysRole> selectRolePage(SysRole role, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(role);
        QueryUtils.applyOrderBy(query, pageQuery, SysRoleTableDef.SYS_ROLE.ROLE_ID, true);
        return roleMapper.paginate(pageQuery.page(), query);
    }

    @Override
    @DataScope
    public List<SysRole> selectRoleList(SysRole role) {
        QueryWrapper query = buildQuery(role);
        query.orderBy(SysRoleTableDef.SYS_ROLE.ROLE_SORT, true);
        return roleMapper.selectListByQuery(query);
    }

    @Override
    public List<SysRole> selectRolesByUserId(Long userId) {
        List<SysRole> roles = roleMapper.selectListByQuery(
                QueryWrapper.create().orderBy(SysRoleTableDef.SYS_ROLE.ROLE_SORT, true));
        Set<Long> ownedRoleIds = userRoleMapper.selectListByQuery(
                        QueryWrapper.create().where(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.eq(userId)))
                .stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        for (SysRole role : roles) {
            role.setFlag(ownedRoleIds.contains(role.getRoleId()) ? "true" : "false");
        }
        return roles;
    }

    @Override
    public List<SysRole> selectRolesByUser(Long userId) {
        QueryWrapper roleIdsQuery = QueryWrapper.create()
                .select(SysUserRoleTableDef.SYS_USER_ROLE.ROLE_ID)
                .from(SysUserRoleTableDef.SYS_USER_ROLE)
                .where(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.eq(userId));
        return roleMapper.selectListByQuery(QueryWrapper.create()
                .where(SysRoleTableDef.SYS_ROLE.ROLE_ID.in(roleIdsQuery))
                .and(SysRoleTableDef.SYS_ROLE.STATUS.eq("0")));
    }

    @Override
    public Set<String> selectRolePermissionByUserId(Long userId) {
        return selectRolesByUser(userId).stream()
                .map(SysRole::getRoleKey)
                .filter(StringUtils::isNotBlank)
                .collect(Collectors.toSet());
    }

    @Override
    public SysRole selectRoleById(Long roleId) {
        return roleMapper.selectOneById(roleId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean insertRole(SysRole role) {
        if (!checkRoleNameUnique(role)) {
            throw new ServiceException("新增角色'" + role.getRoleName() + "'失败，角色名称已存在");
        }
        if (!checkRoleKeyUnique(role)) {
            throw new ServiceException("新增角色'" + role.getRoleName() + "'失败，权限字符已存在");
        }
        AuditUtils.fillCreate(role);
        boolean result = roleMapper.insertSelective(role) > 0;
        insertRoleMenu(role);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateRole(SysRole role) {
        checkRoleAllowed(role);
        if (!checkRoleNameUnique(role)) {
            throw new ServiceException("修改角色'" + role.getRoleName() + "'失败，角色名称已存在");
        }
        if (!checkRoleKeyUnique(role)) {
            throw new ServiceException("修改角色'" + role.getRoleName() + "'失败，权限字符已存在");
        }
        AuditUtils.fillUpdate(role);
        boolean result = roleMapper.update(role, true) > 0;
        roleMenuMapper.deleteByQuery(
                QueryWrapper.create().where(SysRoleMenuTableDef.SYS_ROLE_MENU.ROLE_ID.eq(role.getRoleId())));
        insertRoleMenu(role);
        return result;
    }

    @Override
    public boolean updateRoleStatus(Long roleId, String status) {
        SysRole role = roleMapper.selectOneById(roleId);
        if (role == null) {
            throw new ServiceException("角色不存在");
        }
        checkRoleAllowed(role);
        SysRole update = new SysRole();
        update.setRoleId(roleId);
        update.setStatus(status);
        AuditUtils.fillUpdate(update);
        return roleMapper.update(update, true) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDataScope(SysRole role) {
        checkRoleAllowed(role);
        if ("2".equals(role.getDataScope()) && role.getDeptIds() != null) {
            roleDeptMapper.deleteByQuery(
                    QueryWrapper.create().where(SysRoleDeptTableDef.SYS_ROLE_DEPT.ROLE_ID.eq(role.getRoleId())));
            if (role.getDeptIds().length > 0) {
                List<SysRoleDept> list = Arrays.stream(role.getDeptIds())
                        .map(deptId -> new SysRoleDept(role.getRoleId(), deptId))
                        .toList();
                roleDeptMapper.insertBatch(list);
            }
        }
        SysRole update = new SysRole();
        update.setRoleId(role.getRoleId());
        update.setDataScope(role.getDataScope());
        AuditUtils.fillUpdate(update);
        return roleMapper.update(update, true) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteRoleByIds(Long[] roleIds) {
        for (Long roleId : roleIds) {
            SysRole role = roleMapper.selectOneById(roleId);
            if (role == null) {
                continue;
            }
            checkRoleAllowed(role);
            if (countUserRoleByRoleId(roleId) > 0) {
                throw new ServiceException(role.getRoleName() + " 已分配用户，不能删除");
            }
            roleMapper.deleteById(roleId);
            roleMenuMapper.deleteByQuery(
                    QueryWrapper.create().where(SysRoleMenuTableDef.SYS_ROLE_MENU.ROLE_ID.eq(roleId)));
            roleDeptMapper.deleteByQuery(
                    QueryWrapper.create().where(SysRoleDeptTableDef.SYS_ROLE_DEPT.ROLE_ID.eq(roleId)));
        }
        return true;
    }

    @Override
    public boolean checkRoleNameUnique(SysRole role) {
        SysRoleTableDef table = SysRoleTableDef.SYS_ROLE;
        QueryWrapper query = QueryWrapper.create().where(table.ROLE_NAME.eq(role.getRoleName()));
        if (role.getRoleId() != null) {
            query.and(table.ROLE_ID.ne(role.getRoleId()));
        }
        return roleMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public boolean checkRoleKeyUnique(SysRole role) {
        SysRoleTableDef table = SysRoleTableDef.SYS_ROLE;
        QueryWrapper query = QueryWrapper.create().where(table.ROLE_KEY.eq(role.getRoleKey()));
        if (role.getRoleId() != null) {
            query.and(table.ROLE_ID.ne(role.getRoleId()));
        }
        return roleMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public void checkRoleAllowed(SysRole role) {
        if (role.getRoleId() != null && ADMIN_ROLE_ID.equals(role.getRoleId())) {
            throw new ServiceException("不允许操作超级管理员角色");
        }
    }

    @Override
    public void checkRoleDataScope(Long roleId) {
        if (SecurityUtils.isAdmin()) {
            return;
        }
        SysRole query = new SysRole();
        query.setRoleId(roleId);
        List<SysRole> roles = applicationContext.getBean(ISysRoleService.class).selectRoleList(query);
        if (roles.isEmpty()) {
            throw new ServiceException("没有权限访问角色数据");
        }
    }

    @Override
    public int countUserRoleByRoleId(Long roleId) {
        long count = userRoleMapper.selectCountByQuery(
                QueryWrapper.create().where(SysUserRoleTableDef.SYS_USER_ROLE.ROLE_ID.eq(roleId)));
        return (int) count;
    }

    @Override
    public boolean cancelAuthUser(Long roleId, Long userId) {
        userRoleMapper.deleteByQuery(QueryWrapper.create()
                .where(SysUserRoleTableDef.SYS_USER_ROLE.ROLE_ID.eq(roleId))
                .and(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.eq(userId)));
        return true;
    }

    @Override
    public boolean cancelAuthUserAll(Long roleId, Long[] userIds) {
        userRoleMapper.deleteByQuery(QueryWrapper.create()
                .where(SysUserRoleTableDef.SYS_USER_ROLE.ROLE_ID.eq(roleId))
                .and(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.in(Arrays.asList(userIds))));
        return true;
    }

    @Override
    public List<Long> selectRoleMenuIds(Long roleId) {
        return roleMenuMapper.selectListByQuery(
                        QueryWrapper.create().where(SysRoleMenuTableDef.SYS_ROLE_MENU.ROLE_ID.eq(roleId)))
                .stream().map(SysRoleMenu::getMenuId).toList();
    }

    @Override
    public List<Long> selectRoleDeptIds(Long roleId) {
        return roleDeptMapper.selectListByQuery(
                        QueryWrapper.create().where(SysRoleDeptTableDef.SYS_ROLE_DEPT.ROLE_ID.eq(roleId)))
                .stream().map(SysRoleDept::getDeptId).toList();
    }

    private void insertRoleMenu(SysRole role) {
        Long[] menuIds = role.getMenuIds();
        if (menuIds != null && menuIds.length > 0 && role.getRoleId() != null) {
            List<SysRoleMenu> list = Arrays.stream(menuIds)
                    .map(menuId -> new SysRoleMenu(role.getRoleId(), menuId))
                    .toList();
            roleMenuMapper.insertBatch(list);
        }
    }

    private QueryWrapper buildQuery(SysRole role) {
        SysRoleTableDef table = SysRoleTableDef.SYS_ROLE;
        QueryWrapper query = QueryWrapper.create()
                .where(table.ROLE_NAME.like(role.getRoleName()).when(StringUtils.isNotBlank(role.getRoleName())))
                .and(table.ROLE_KEY.like(role.getRoleKey()).when(StringUtils.isNotBlank(role.getRoleKey())))
                .and(table.STATUS.eq(role.getStatus()).when(StringUtils.isNotBlank(role.getStatus())))
                .and(table.ROLE_ID.eq(role.getRoleId()).when(role.getRoleId() != null));
        QueryCondition scope = roleScopeCondition(role);
        if (scope != null) {
            query.and(scope);
        }
        QueryUtils.applyDateRange(query, table.CREATE_TIME, role.getParams());
        return query;
    }

    /**
     * 角色列表数据权限：角色 -> 用户 -> 部门 穿透过滤。
     */
    private QueryCondition roleScopeCondition(SysRole role) {
        List<Long> deptIds = role.getDataScopeDeptIds();
        boolean selfScope = role.isSelfScope();
        if (deptIds == null && !selfScope) {
            return null;
        }
        SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
        QueryWrapper roleSub = QueryWrapper.create().select(userRole.ROLE_ID).from(userRole);
        if (deptIds == null) {
            roleSub.where(userRole.USER_ID.eq(SecurityUtils.getUserId()));
        } else {
            QueryColumn deptColumn = SysUserTableDef.SYS_USER.DEPT_ID;
            QueryCondition deptCondition = DataScopeUtils.deptCondition(deptColumn, deptIds);
            QueryWrapper userSub = QueryWrapper.create()
                    .select(SysUserTableDef.SYS_USER.USER_ID)
                    .from(SysUserTableDef.SYS_USER)
                    .where(deptCondition);
            QueryCondition userCondition = userRole.USER_ID.in(userSub);
            if (selfScope) {
                userCondition = userCondition.or(userRole.USER_ID.eq(SecurityUtils.getUserId()));
            }
            roleSub.where(userCondition);
        }
        return SysRoleTableDef.SYS_ROLE.ROLE_ID.in(roleSub);
    }
}