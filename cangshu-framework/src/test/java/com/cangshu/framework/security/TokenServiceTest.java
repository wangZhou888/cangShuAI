package com.cangshu.framework.security;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.constant.Constants;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 会话绝对上限判定：滑动续期与绝对上限正交，超限必须销毁会话而非放行。
 */
class TokenServiceTest {

    private static final String SECRET = "unit-test-secret-key-must-be-at-least-32-chars";
    private static final String UUID = "login-uuid-1";
    private static final String SESSION_KEY = CacheConstants.LOGIN_TOKEN_KEY + UUID;
    private static final long MINUTE = 60_000L;

    private RedisCache redisCache;
    private TokenService tokenService;

    @BeforeEach
    void setUp() {
        redisCache = mock(RedisCache.class);
        tokenService = new TokenService();
        ReflectionTestUtils.setField(tokenService, "header", "Authorization");
        ReflectionTestUtils.setField(tokenService, "secret", SECRET);
        ReflectionTestUtils.setField(tokenService, "expireMinutes", 30L);
        ReflectionTestUtils.setField(tokenService, "maxSessionMinutes", 720L);
        ReflectionTestUtils.setField(tokenService, "redisCache", redisCache);
    }

    private MockHttpServletRequest request(LoginUser loginUser) {
        when(redisCache.getCacheObject(SESSION_KEY)).thenReturn(loginUser);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization",
                JwtUtils.create(SECRET, Map.of(Constants.LOGIN_USER_KEY, UUID)));
        return request;
    }

    private LoginUser sessionLoggedIn(long millisAgo) {
        LoginUser loginUser = new LoginUser();
        loginUser.setToken(UUID);
        loginUser.setLoginTime(System.currentTimeMillis() - millisAgo);
        loginUser.setExpireTime(System.currentTimeMillis() + 30 * MINUTE);
        return loginUser;
    }

    @Test
    void withinMaxSessionPassesAndSlidesTtl() {
        LoginUser loginUser = sessionLoggedIn(10 * MINUTE);

        LoginUser resolved = tokenService.getLoginUser(request(loginUser));

        assertNotNull(resolved);
        verify(redisCache).expire(SESSION_KEY, 30L, TimeUnit.MINUTES);
        verify(redisCache, never()).deleteObject(anyString());
    }

    @Test
    void beyondMaxSessionDestroysSessionInsteadOfRenewing() {
        LoginUser loginUser = sessionLoggedIn(721 * MINUTE);

        assertNull(tokenService.getLoginUser(request(loginUser)));

        verify(redisCache).deleteObject(SESSION_KEY);
        verify(redisCache, never()).expire(anyString(), anyLong(), any(TimeUnit.class));
    }

    @Test
    void sessionWithoutLoginTimeIsTreatedAsExpired() {
        LoginUser loginUser = sessionLoggedIn(0L);
        loginUser.setLoginTime(null);

        assertNull(tokenService.getLoginUser(request(loginUser)));

        verify(redisCache).deleteObject(SESSION_KEY);
    }

    @Test
    void tokenSignedWithAnotherSecretNeverTouchesRedis() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization",
                JwtUtils.create("totally-different-secret-key-also-32-chars-long",
                        Map.of(Constants.LOGIN_USER_KEY, UUID)));

        assertNull(tokenService.getLoginUser(request));

        verify(redisCache, never()).getCacheObject(anyString());
    }
}
