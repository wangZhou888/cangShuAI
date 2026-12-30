package com.cangshu.framework.security;

import com.cangshu.common.core.domain.model.LoginUser;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * JWT 认证过滤器：解析令牌并将登录用户写入 SecurityContext。
 */
@Component
public class JwtAuthenticationTokenFilter extends OncePerRequestFilter {

    @Autowired
    private TokenService tokenService;

    /**
     * SSE / Flux 等异步请求在「完成阶段」由容器发起一次 ASYNC 二次 dispatch，
     * 而 OncePerRequestFilter 默认跳过 ASYNC dispatch（shouldNotFilterAsyncDispatch=true）。
     * 项目为无状态（STATELESS）Jwt 认证，SecurityContext 不跨 dispatch 保留，若此处跳过，
     * 二次 dispatch 时 SecurityContextHolder 为空，AuthorizationFilter 会误判未认证抛 Access Denied
     * （且此时 SSE 响应已 committed 无法返回错误体）。故覆写为 false，让本过滤器在 ASYNC
     * dispatch 上重新解析 Authorization 头（原始 request 头仍在）并回填认证上下文。
     */
    @Override
    protected boolean shouldNotFilterAsyncDispatch() {
        return false;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        LoginUser loginUser = tokenService.getLoginUser(request);
        if (loginUser != null && SecurityContextHolder.getContext().getAuthentication() == null) {
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(loginUser, null, loginUser.getAuthorities());
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authentication);
        }
        chain.doFilter(request, response);
    }
}