package com.cangshu.framework.security.handle;

import com.cangshu.common.core.domain.R;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.ServletUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * 权限不足处理：返回 403 JSON。
 */
@Component
public class AccessDeniedHandlerImpl implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException) {
        ServletUtils.renderString(response,
                JsonUtils.toJsonString(R.fail(R.FORBIDDEN, "没有权限，请联系管理员授权")));
    }
}