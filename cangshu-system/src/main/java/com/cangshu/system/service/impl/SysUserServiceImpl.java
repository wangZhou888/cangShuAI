package com.cangshu.system.service.impl;

import com.cangshu.common.annotation.DataScope;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.entity.SysDept;
import com.cangshu.common.core.domain.entity.SysRole;
import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.core.domain.entity.table.SysDeptTableDef;
import com.cangshu.common.core.domain.entity.table.SysRoleTableDef;
import com.cangshu.common.core.domain.entity.table.SysUserTableDef;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.DataScopeUtils;
import com.cangshu.common.utils.DateUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysPost;
import com.cangshu.system.domain.SysUserPost;
import com.cangshu.system.domain.SysUserRole;
import com.cangshu.system.domain.table.SysPostTableDef;
import com.cangshu.system.domain.table.SysUserPostTableDef;
import com.cangshu.system.domain.table.SysUserRoleTableDef;
import com.cangshu.system.mapper.SysDeptMapper;
import com.cangshu.system.mapper.SysPostMapper;
import com.cangshu.system.mapper.SysRoleMapper;
import com.cangshu.system.mapper.SysUserMapper;
import com.cangshu.system.mapper.SysUserPostMapper;
import com.cangshu.system.mapper.SysUserRoleMapper;
import com.cangshu.system.service.ISysUserService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户业务实现。
 */
@Service
public class SysUserServiceImpl implements ISysUserService {

    private static final String DEFAULT_PASSWORD = "123456";

    @Autowired
    private SysUserMapper userMapper;

    @Autowired
    private SysRoleMapper roleMapper;

    @Autowired
    private SysUserRoleMapper userRoleMapper;

    @Autowired
    private SysUserPostMapper userPostMapper;

    @Autowired
    private SysDeptMapper deptMapper;

    @Autowired
    private SysPostMapper postMapper;

    @Autowired
    private ApplicationContext applicationContext;

    @Override
    @DataScope
    public Page<SysUser> selectUserPage(SysUser user, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(user);
        QueryUtils.applyOrderBy(query, pageQuery, SysUserTableDef.SYS_USER.USER_ID, true);
        Page<SysUser> page = userMapper.paginate(pageQuery.page(), query);
        fillDeptName(page.getRecords());
        return page;
    }

    @Override
    @DataScope
    public List<SysUser> selectUserList(SysUser user) {
        List<SysUser> users = userMapper.selectListByQuery(
                buildQuery(user).orderBy(SysUserTableDef.SYS_USER.USER_ID, true));
        fillDeptName(users);
        return users;
    }

    @Override
    @DataScope
    public Page<SysUser> selectAllocatedPage(SysUser user, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(user);
        SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
        query.and(SysUserTableDef.SYS_USER.USER_ID.in(QueryWrapper.create()
                .select(userRole.USER_ID)
                .from(userRole)
                .where(userRole.ROLE_ID.eq(user.getRoleId()))));
        QueryUtils.applyOrderBy(query, pageQuery, SysUserTableDef.SYS_USER.USER_ID, true);
        Page<SysUser> page = userMapper.paginate(pageQuery.page(), query);
        fillDeptName(page.getRecords());
        return page;
    }

    @Override
    @DataScope
    public Page<SysUser> selectUnallocatedPage(SysUser user, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(user);
        SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
        query.and(SysUserTableDef.SYS_USER.USER_ID.notIn(QueryWrapper.create()
                .select(userRole.USER_ID)
                .from(userRole)
                .where(userRole.ROLE_ID.eq(user.getRoleId()))));
        QueryUtils.applyOrderBy(query, pageQuery, SysUserTableDef.SYS_USER.USER_ID, true);
        Page<SysUser> page = userMapper.paginate(pageQuery.page(), query);
        fillDeptName(page.getRecords());
        return page;
    }

    @Override
    public SysUser selectUserByUserName(String userName) {
        return userMapper.selectOneByQuery(
                QueryWrapper.create().where(SysUserTableDef.SYS_USER.USER_NAME.eq(userName)));
    }

    @Override
    public SysUser selectUserById(Long userId) {
        SysUser user = userMapper.selectOneById(userId);
        if (user == null) {
            return null;
        }
        SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
        SysRoleTableDef role = SysRoleTableDef.SYS_ROLE;
        List<SysRole> roles = roleMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(role.ROLE_ID.in(QueryWrapper.create()
                                .select(userRole.ROLE_ID)
                                .from(userRole)
                                .where(userRole.USER_ID.eq(userId))))
                        .orderBy(role.ROLE_SORT, true));
        user.setRoles(roles);
        user.setRoleIds(roles.stream().map(SysRole::getRoleId).toArray(Long[]::new));
        user.setPostIds(userPostMapper.selectListByQuery(
                        QueryWrapper.create().where(SysUserPostTableDef.SYS_USER_POST.USER_ID.eq(userId)))
                .stream().map(SysUserPost::getPostId).toArray(Long[]::new));
        user.setDept(deptMapper.selectOneById(user.getDeptId()));
        return user;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean insertUser(SysUser user) {
        if (!checkUserNameUnique(user)) {
            throw new ServiceException("新增用户'" + user.getUserName() + "'失败，登录账号已存在");
        }
        if (StringUtils.isNotBlank(user.getPhonenumber()) && !checkPhoneUnique(user)) {
            throw new ServiceException("新增用户'" + user.getUserName() + "'失败，手机号码已存在");
        }
        if (StringUtils.isNotBlank(user.getEmail()) && !checkEmailUnique(user)) {
            throw new ServiceException("新增用户'" + user.getUserName() + "'失败，邮箱账号已存在");
        }
        String password = StringUtils.isNotBlank(user.getPassword()) ? user.getPassword() : DEFAULT_PASSWORD;
        user.setPassword(SecurityUtils.encryptPassword(password));
        if (StringUtils.isBlank(user.getStatus())) {
            user.setStatus("0");
        }
        AuditUtils.fillCreate(user);
        boolean result = userMapper.insertSelective(user) > 0;
        insertUserRole(user);
        insertUserPost(user);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUser(SysUser user) {
        checkUserAllowed(user);
        checkUserDataScope(user.getUserId());
        if (!checkUserNameUnique(user)) {
            throw new ServiceException("修改用户'" + user.getUserName() + "'失败，登录账号已存在");
        }
        if (StringUtils.isNotBlank(user.getPhonenumber()) && !checkPhoneUnique(user)) {
            throw new ServiceException("修改用户'" + user.getUserName() + "'失败，手机号码已存在");
        }
        if (StringUtils.isNotBlank(user.getEmail()) && !checkEmailUnique(user)) {
            throw new ServiceException("修改用户'" + user.getUserName() + "'失败，邮箱账号已存在");
        }
        AuditUtils.fillUpdate(user);
        boolean result = userMapper.update(user, true) > 0;
        userRoleMapper.deleteByQuery(
                QueryWrapper.create().where(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.eq(user.getUserId())));
        insertUserRole(user);
        userPostMapper.deleteByQuery(
                QueryWrapper.create().where(SysUserPostTableDef.SYS_USER_POST.USER_ID.eq(user.getUserId())));
        insertUserPost(user);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean insertUserAuth(Long userId, Long[] roleIds) {
        userRoleMapper.deleteByQuery(
                QueryWrapper.create().where(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.eq(userId)));
        if (roleIds != null && roleIds.length > 0) {
            List<SysUserRole> list = Arrays.stream(roleIds)
                    .map(roleId -> new SysUserRole(userId, roleId))
                    .toList();
            userRoleMapper.insertBatch(list);
        }
        return true;
    }

    @Override
    public boolean updateUserStatus(Long userId, String status) {
        SysUser user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }
        checkUserAllowed(user);
        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setStatus(status);
        AuditUtils.fillUpdate(update);
        return userMapper.update(update, true) > 0;
    }

    @Override
    public boolean updateUserProfile(SysUser user) {
        SysUser update = new SysUser();
        update.setUserId(user.getUserId());
        update.setNickName(user.getNickName());
        update.setEmail(user.getEmail());
        update.setPhonenumber(user.getPhonenumber());
        update.setSex(user.getSex());
        AuditUtils.fillUpdate(update);
        return userMapper.update(update, true) > 0;
    }

    @Override
    public boolean updateUserAvatar(String userName, String avatar) {
        SysUser update = new SysUser();
        update.setAvatar(avatar);
        return userMapper.updateByQuery(update, true,
                QueryWrapper.create().where(SysUserTableDef.SYS_USER.USER_NAME.eq(userName))) > 0;
    }

    @Override
    public boolean updateLoginInfo(Long userId, String ip) {
        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setLoginIp(ip);
        update.setLoginDate(DateUtils.now());
        return userMapper.update(update, true) > 0;
    }

    @Override
    public boolean resetPassword(Long userId, String password) {
        SysUser update = new SysUser();
        update.setUserId(userId);
        update.setPassword(SecurityUtils.encryptPassword(password));
        AuditUtils.fillUpdate(update);
        return userMapper.update(update, true) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserByIds(Long[] userIds) {
        for (Long userId : userIds) {
            SysUser user = userMapper.selectOneById(userId);
            if (user == null) {
                continue;
            }
            checkUserAllowed(user);
            checkUserDataScope(userId);
            userMapper.deleteById(userId);
            userRoleMapper.deleteByQuery(
                    QueryWrapper.create().where(SysUserRoleTableDef.SYS_USER_ROLE.USER_ID.eq(userId)));
            userPostMapper.deleteByQuery(
                    QueryWrapper.create().where(SysUserPostTableDef.SYS_USER_POST.USER_ID.eq(userId)));
        }
        return true;
    }

    @Override
    public boolean checkUserNameUnique(SysUser user) {
        SysUserTableDef table = SysUserTableDef.SYS_USER;
        QueryWrapper query = QueryWrapper.create().where(table.USER_NAME.eq(user.getUserName()));
        if (user.getUserId() != null) {
            query.and(table.USER_ID.ne(user.getUserId()));
        }
        return userMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public boolean checkPhoneUnique(SysUser user) {
        SysUserTableDef table = SysUserTableDef.SYS_USER;
        QueryWrapper query = QueryWrapper.create().where(table.PHONENUMBER.eq(user.getPhonenumber()));
        if (user.getUserId() != null) {
            query.and(table.USER_ID.ne(user.getUserId()));
        }
        return userMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public boolean checkEmailUnique(SysUser user) {
        SysUserTableDef table = SysUserTableDef.SYS_USER;
        QueryWrapper query = QueryWrapper.create().where(table.EMAIL.eq(user.getEmail()));
        if (user.getUserId() != null) {
            query.and(table.USER_ID.ne(user.getUserId()));
        }
        return userMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public void checkUserAllowed(SysUser user) {
        if (user.getUserId() != null && user.isAdmin()) {
            throw new ServiceException("不允许操作超级管理员用户");
        }
    }

    @Override
    public void checkUserDataScope(Long userId) {
        if (SecurityUtils.isAdmin()) {
            return;
        }
        SysUser query = new SysUser();
        query.setUserId(userId);
        Page<SysUser> page = applicationContext.getBean(ISysUserService.class).selectUserPage(query, new PageQuery());
        if (page.getRecords().isEmpty()) {
            throw new ServiceException("没有权限访问用户数据");
        }
    }

    @Override
    public String selectUserRoleGroup(String userName) {
        SysUser user = selectUserByUserName(userName);
        if (user == null) {
            return "";
        }
        SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
        List<SysRole> roles = roleMapper.selectListByQuery(
                QueryWrapper.create().where(SysRoleTableDef.SYS_ROLE.ROLE_ID.in(QueryWrapper.create()
                        .select(userRole.ROLE_ID)
                        .from(userRole)
                        .where(userRole.USER_ID.eq(user.getUserId())))));
        return roles.stream().map(SysRole::getRoleName).collect(Collectors.joining(","));
    }

    @Override
    public String selectUserPostGroup(String userName) {
        SysUser user = selectUserByUserName(userName);
        if (user == null) {
            return "";
        }
        List<Long> postIds = userPostMapper.selectListByQuery(
                        QueryWrapper.create().where(SysUserPostTableDef.SYS_USER_POST.USER_ID.eq(user.getUserId())))
                .stream().map(SysUserPost::getPostId).toList();
        if (postIds.isEmpty()) {
            return "";
        }
        return postMapper.selectListByQuery(
                        QueryWrapper.create().where(SysPostTableDef.SYS_POST.POST_ID.in(postIds)))
                .stream().map(SysPost::getPostName).collect(Collectors.joining(","));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String importUser(List<SysUser> userList, boolean isUpdateSupport, String operName) {
        if (userList == null || userList.isEmpty()) {
            throw new ServiceException("导入用户数据不能为空");
        }
        int successNum = 0;
        int failureNum = 0;
        StringBuilder successMsg = new StringBuilder();
        StringBuilder failureMsg = new StringBuilder();
        for (SysUser user : userList) {
            try {
                if (StringUtils.isBlank(user.getUserName())) {
                    failureNum++;
                    failureMsg.append("<br/>第 ").append(successNum + failureNum).append(" 行：用户账号为空；");
                    continue;
                }
                SysUser exist = selectUserByUserName(user.getUserName());
                if (exist == null) {
                    String password = StringUtils.isNotBlank(user.getPassword()) ? user.getPassword() : DEFAULT_PASSWORD;
                    user.setPassword(SecurityUtils.encryptPassword(password));
                    if (StringUtils.isBlank(user.getStatus())) {
                        user.setStatus("0");
                    }
                    user.setCreateBy(operName);
                    userMapper.insertSelective(user);
                    successNum++;
                    successMsg.append("<br/>").append(successNum).append("、账号 ").append(user.getUserName()).append(" 导入成功");
                } else if (isUpdateSupport) {
                    if (StringUtils.isNotBlank(user.getPassword())) {
                        user.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
                    }
                    user.setUserId(exist.getUserId());
                    user.setUpdateBy(operName);
                    userMapper.update(user, true);
                    successNum++;
                    successMsg.append("<br/>").append(successNum).append("、账号 ").append(user.getUserName()).append(" 更新成功");
                } else {
                    failureNum++;
                    failureMsg.append("<br/>").append(failureNum).append("、账号 ").append(user.getUserName()).append(" 已存在；");
                }
            } catch (Exception e) {
                failureNum++;
                failureMsg.append("<br/>").append(failureNum).append("、账号 ").append(user.getUserName())
                        .append(" 导入失败：").append(e.getMessage());
            }
        }
        if (failureNum > 0) {
            return "导入完成，成功 " + successNum + " 条，失败 " + failureNum + " 条。失败详情：" + failureMsg;
        }
        return "数据全部导入成功，共 " + successNum + " 条。" + successMsg;
    }

    private void insertUserRole(SysUser user) {
        Long[] roleIds = user.getRoleIds();
        if (roleIds != null && roleIds.length > 0 && user.getUserId() != null) {
            List<SysUserRole> list = Arrays.stream(roleIds)
                    .map(roleId -> new SysUserRole(user.getUserId(), roleId))
                    .toList();
            userRoleMapper.insertBatch(list);
        }
    }

    private void insertUserPost(SysUser user) {
        Long[] postIds = user.getPostIds();
        if (postIds != null && postIds.length > 0 && user.getUserId() != null) {
            List<SysUserPost> list = Arrays.stream(postIds)
                    .map(postId -> new SysUserPost(user.getUserId(), postId))
                    .toList();
            userPostMapper.insertBatch(list);
        }
    }

    /** 批量填充部门名称（列表展示） */
    private void fillDeptName(List<SysUser> users) {
        if (users == null || users.isEmpty()) {
            return;
        }
        Set<Long> deptIds = users.stream()
                .map(SysUser::getDeptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (deptIds.isEmpty()) {
            return;
        }
        List<SysDept> depts = deptMapper.selectListByQuery(
                QueryWrapper.create().where(SysDeptTableDef.SYS_DEPT.DEPT_ID.in(deptIds)));
        Map<Long, String> deptNames = depts.stream()
                .collect(Collectors.toMap(SysDept::getDeptId, SysDept::getDeptName, (a, b) -> a));
        users.forEach(user -> user.setDeptName(deptNames.get(user.getDeptId())));
    }

    private QueryWrapper buildQuery(SysUser user) {
        SysUserTableDef table = SysUserTableDef.SYS_USER;
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_ID.eq(user.getUserId()).when(user.getUserId() != null))
                .and(table.USER_NAME.like(user.getUserName()).when(StringUtils.isNotBlank(user.getUserName())))
                .and(table.PHONENUMBER.like(user.getPhonenumber()).when(StringUtils.isNotBlank(user.getPhonenumber())))
                .and(table.STATUS.eq(user.getStatus()).when(StringUtils.isNotBlank(user.getStatus())));
        if (user.getDeptId() != null) {
            QueryWrapper deptSub = QueryWrapper.create()
                    .select(SysDeptTableDef.SYS_DEPT.DEPT_ID)
                    .from(SysDeptTableDef.SYS_DEPT)
                    .where("dept_id = " + user.getDeptId() + " or find_in_set(" + user.getDeptId() + ", ancestors)");
            query.and(table.DEPT_ID.in(deptSub));
        }
        if (user.getRoleId() != null) {
            SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
            query.and(table.USER_ID.in(QueryWrapper.create()
                    .select(userRole.USER_ID)
                    .from(userRole)
                    .where(userRole.ROLE_ID.eq(user.getRoleId()))));
        }
        QueryCondition scope = DataScopeUtils.build(table.DEPT_ID, table.USER_ID, user);
        if (scope != null) {
            query.and(scope);
        }
        QueryUtils.applyDateRange(query, table.CREATE_TIME, user.getParams());
        return query;
    }
}