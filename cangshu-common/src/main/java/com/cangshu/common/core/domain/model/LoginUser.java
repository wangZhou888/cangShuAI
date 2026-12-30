package com.cangshu.common.core.domain.model;

import com.cangshu.common.core.domain.entity.SysUser;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Getter;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 登录用户身份信息（缓存于 Redis）。
 */
@Getter
@Setter
public class LoginUser implements UserDetails {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private Long deptId;

    /** 唯一登录标识（JWT 载荷中的 login_user_key） */
    private String token;

    /** 登录时间戳 */
    private Long loginTime;

    /** 过期时间戳 */
    private Long expireTime;

    /** 登录 IP */
    private String ipaddr;

    /** 浏览器 */
    private String browser;

    /** 操作系统 */
    private String os;

    /** 权限标识集合 */
    private Set<String> permissions;

    /** 用户信息 */
    private SysUser user;

    public LoginUser() {
        super();
    }

    public LoginUser(SysUser user, Set<String> permissions) {
        this.user = user;
        this.userId = user.getUserId();
        this.deptId = user.getDeptId();
        this.permissions = permissions;
    }

    @Override
    @JsonIgnore
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getUserName();
    }

    @Override
    @JsonIgnore
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    @JsonIgnore
    public boolean isEnabled() {
        return true;
    }

    @Override
    @JsonIgnore
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (permissions == null) {
            return Set.of();
        }
        return permissions.stream().map(SimpleGrantedAuthority::new).collect(Collectors.toSet());
    }
}