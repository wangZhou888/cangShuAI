package com.cangshu.framework.interceptor;

import com.cangshu.common.annotation.RepeatSubmit;
import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.ServletUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

/**
 * 防重复提交拦截器：Redis setIfAbsent 在注解指定间隔内锁定同一提交。
 */
@Component
public class RepeatSubmitInterceptor implements HandlerInterceptor {

    @Autowired
    private RedisCache redisCache;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (handler instanceof HandlerMethod handlerMethod) {
            RepeatSubmit annotation = handlerMethod.getMethodAnnotation(RepeatSubmit.class);
            if (annotation != null && isRepeatSubmit(request, annotation)) {
                ServletUtils.renderString(response, JsonUtils.toJsonString(R.fail(annotation.message())));
                return false;
            }
        }
        return true;
    }

    private boolean isRepeatSubmit(HttpServletRequest request, RepeatSubmit annotation) {
        String raw = buildRaw(request);
        String key = CacheConstants.REPEAT_SUBMIT_KEY + md5Hex(raw);
        Boolean absent = redisCache.redisTemplate.opsForValue()
                .setIfAbsent(key, "1", Duration.ofMillis(annotation.interval()));
        return !Boolean.TRUE.equals(absent);
    }

    private String buildRaw(HttpServletRequest request) {
        String username;
        try {
            LoginUser loginUser = SecurityUtils.getLoginUser();
            username = loginUser.getUsername();
        } catch (Exception e) {
            username = "anonymous";
        }
        StringBuilder builder = new StringBuilder()
                .append(username).append(':')
                .append(request.getMethod()).append(':')
                .append(request.getRequestURI()).append(':')
                .append(request.getQueryString() == null ? "" : request.getQueryString());
        for (Map.Entry<String, String[]> entry : new TreeMap<>(request.getParameterMap()).entrySet()) {
            builder.append('|').append(entry.getKey()).append('=').append(String.join(",", entry.getValue()));
        }
        return builder.toString();
    }

    private String md5Hex(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("MD5");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("MD5 不可用", e);
        }
    }
}