package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.entity.SysUser;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 用户业务接口。
 */
public interface ISysUserService {

    Page<SysUser> selectUserPage(SysUser user, PageQuery pageQuery);

    /** 全量查询（导出用） */
    List<SysUser> selectUserList(SysUser user);

    /** 查询已分配该角色的用户（分页） */
    Page<SysUser> selectAllocatedPage(SysUser user, PageQuery pageQuery);

    /** 查询未分配该角色的用户（分页） */
    Page<SysUser> selectUnallocatedPage(SysUser user, PageQuery pageQuery);

    SysUser selectUserByUserName(String userName);

    SysUser selectUserById(Long userId);

    boolean insertUser(SysUser user);

    boolean updateUser(SysUser user);

    /** 授权用户角色 */
    boolean insertUserAuth(Long userId, Long[] roleIds);

    boolean updateUserStatus(Long userId, String status);

    boolean updateUserProfile(SysUser user);

    boolean updateUserAvatar(String userName, String avatar);

    /** 记录登录 IP / 时间 */
    boolean updateLoginInfo(Long userId, String ip);

    boolean resetPassword(Long userId, String password);

    boolean deleteUserByIds(Long[] userIds);

    boolean checkUserNameUnique(SysUser user);

    boolean checkPhoneUnique(SysUser user);

    boolean checkEmailUnique(SysUser user);

    /** 校验是否允许操作（超级管理员不允许被改动/删除） */
    void checkUserAllowed(SysUser user);

    void checkUserDataScope(Long userId);

    /** 用户所属角色组（逗号分隔的角色名） */
    String selectUserRoleGroup(String userName);

    /** 用户所属岗位组（逗号分隔的岗位名） */
    String selectUserPostGroup(String userName);

    /**
     * 导入用户数据。
     *
     * @param userList        导入用户列表
     * @param isUpdateSupport 已存在时是否更新
     * @param operName        操作用户
     * @return 结果消息
     */
    String importUser(List<SysUser> userList, boolean isUpdateSupport, String operName);
}