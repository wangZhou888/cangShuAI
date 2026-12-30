package com.cangshu.framework.security;

import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 自定义权限校验（@PreAuthorize("@ss.hasPermi('system:user:list')")）。
 */
@Service("ss")
public class PermissionService {

    private static final String ALL_PERMISSION = "*:*:*";

    private static final String SUPER_ADMIN = "admin";

    private static final String PERMISSION_DELIMITER = ",";

    private static final String ROLE_DELIMITER = ",";

    /** 是否具有某权限 */
    public boolean hasPermi(String permission) {
        if (StringUtils.isBlank(permission)) {
            return false;
        }
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || StringUtils.isEmpty(loginUser.getPermissions())) {
            return false;
        }
        return hasPermissions(loginUser.getPermissions(), permission);
    }

    public boolean lacksPermi(String permission) {
        return !hasPermi(permission);
    }

    /** 是否具有任一权限（逗号分隔） */
    public boolean hasAnyPermi(String permissions) {
        if (StringUtils.isBlank(permissions)) {
            return false;
        }
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || StringUtils.isEmpty(loginUser.getPermissions())) {
            return false;
        }
        Set<String> authorities = loginUser.getPermissions();
        for (String permission : permissions.split(PERMISSION_DELIMITER)) {
            if (StringUtils.isNotBlank(permission) && hasPermissions(authorities, permission)) {
                return true;
            }
        }
        return false;
    }

    /** 是否具有某角色 */
    public boolean hasRole(String role) {
        if (StringUtils.isBlank(role)) {
            return false;
        }
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || StringUtils.isEmpty(loginUser.getPermissions())) {
            return false;
        }
        return loginUser.getPermissions().contains(SUPER_ADMIN) || loginUser.getPermissions().contains(role);
    }

    public boolean lacksRole(String role) {
        return !hasRole(role);
    }

    /** 是否具有任一角色（逗号分隔） */
    public boolean hasAnyRoles(String roles) {
        if (StringUtils.isBlank(roles)) {
            return false;
        }
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || StringUtils.isEmpty(loginUser.getPermissions())) {
            return false;
        }
        Set<String> authorities = loginUser.getPermissions();
        for (String role : roles.split(ROLE_DELIMITER)) {
            if (StringUtils.isNotBlank(role)
                    && (authorities.contains(SUPER_ADMIN) || authorities.contains(role.trim()))) {
                return true;
            }
        }
        return false;
    }

    private boolean hasPermissions(Set<String> permissions, String permission) {
        return permissions.contains(ALL_PERMISSION) || permissions.contains(StringUtils.trim(permission));
    }

    private LoginUser currentLoginUser() {
        try {
            return SecurityUtils.getLoginUser();
        } catch (Exception e) {
            return null;
        }
    }
}