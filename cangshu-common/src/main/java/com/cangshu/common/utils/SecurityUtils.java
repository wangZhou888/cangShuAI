package com.cangshu.common.utils;

import com.cangshu.common.constant.Constants;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.exception.ServiceException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.util.Objects;

/**
 * 安全服务工具：当前登录用户、密码加密与校验。
 */
public class SecurityUtils {

    private static final BCryptPasswordEncoder PASSWORD_ENCODER = new BCryptPasswordEncoder();

    public static Authentication getAuthentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            throw new ServiceException("获取用户信息异常", R.UNAUTHORIZED);
        }
        return authentication;
    }

    /** 获取当前登录用户 */
    public static LoginUser getLoginUser() {
        Object principal = getAuthentication().getPrincipal();
        if (principal instanceof LoginUser loginUser) {
            return loginUser;
        }
        throw new ServiceException("获取用户信息异常", R.UNAUTHORIZED);
    }

    public static Long getUserId() {
        return getLoginUser().getUserId();
    }

    public static Long getDeptId() {
        return getLoginUser().getDeptId();
    }

    public static String getUsername() {
        return getLoginUser().getUsername();
    }

    /** 是否超级管理员 */
    public static boolean isAdmin() {
        return Constants.ADMIN_USER_ID.equals(getUserId());
    }

    public static boolean isAdmin(Long userId) {
        return userId != null && Constants.ADMIN_USER_ID.equals(userId);
    }

    /** BCrypt 加密 */
    public static String encryptPassword(String password) {
        return PASSWORD_ENCODER.encode(password);
    }

    /** 密码比对 */
    public static boolean matchesPassword(String rawPassword, String encodedPassword) {
        return PASSWORD_ENCODER.matches(rawPassword, encodedPassword);
    }

    /** 对象是否为空（占位，避免直接使用 Objects 判空散落各处） */
    public static <T> boolean isNull(T value) {
        return Objects.isNull(value);
    }
}