package com.cangshu.framework.security.service;

import com.cangshu.common.constant.Constants;
import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

/**
 * 认证用户加载：校验用户存在性与状态，构建 LoginUser。
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    private ISysUserService userService;

    @Autowired
    private SysPermissionService permissionService;

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        SysUser user = userService.selectUserByUserName(username);
        if (user == null) {
            throw new ServiceException("登录用户：" + username + " 不存在");
        }
        if (Constants.DEL_FLAG_DELETED.equals(user.getDelFlag())) {
            throw new ServiceException("对不起，您的账号：" + username + " 已被删除");
        }
        if (Constants.STATUS_DISABLE.equals(user.getStatus())) {
            throw new ServiceException("对不起，您的账号：" + username + " 已停用");
        }
        return createLoginUser(user);
    }

    public UserDetails createLoginUser(SysUser user) {
        Set<String> permissions = new HashSet<>(permissionService.getMenuPermission(user));
        permissions.addAll(permissionService.getRolePermission(user));
        return new LoginUser(user, permissions);
    }
}