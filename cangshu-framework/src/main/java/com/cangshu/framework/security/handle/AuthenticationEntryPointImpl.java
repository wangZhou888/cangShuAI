package com.cangshu.framework.security.handle;

import com.cangshu.common.core.domain.R;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.ServletUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * 未认证请求处理：返回 401 JSON。
 */
@Component
public class AuthenticationEntryPointImpl implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException authException) {
        ServletUtils.renderString(response,
                JsonUtils.toJsonString(R.fail(R.UNAUTHORIZED, "请求访问：" + request.getRequestURI() + "，认证失败，无法访问系统资源")));
    }
}