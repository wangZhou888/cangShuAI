package com.cangshu.framework.security.service;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.constant.Constants;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.core.text.Convert;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.framework.manager.AsyncManager;
import com.cangshu.framework.manager.factory.AsyncFactory;
import com.cangshu.framework.security.TokenService;
import com.cangshu.system.service.ISysConfigService;
import com.cangshu.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 登录校验：验证码、失败锁定、认证与令牌签发。
 */
@Service
public class SysLoginService {

    private static final String CAPTCHA_ENABLED_KEY = "sys.account.captchaEnabled";
    private static final String MAX_RETRY_COUNT_KEY = "sys.account.maxRetryCount";
    private static final String LOCK_TIME_KEY = "sys.account.lockTime";

    private static final int DEFAULT_MAX_RETRY_COUNT = 5;
    private static final int DEFAULT_LOCK_MINUTES = 10;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private ISysConfigService configService;

    @Autowired
    private ISysUserService userService;

    /** 登录：返回 JWT 令牌 */
    public String login(String username, String password, String code, String uuid) {
        validateCaptcha(username, code, uuid);
        checkLocked(username);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(username, password));
        } catch (BadCredentialsException e) {
            increaseFailure(username);
            AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.LOGIN_FAIL, "用户名或密码错误"));
            throw new ServiceException("用户名或密码错误");
        } catch (Exception e) {
            AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.LOGIN_FAIL, e.getMessage()));
            throw new ServiceException(e.getMessage());
        }
        clearFailure(username);
        AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.LOGIN_SUCCESS, "登录成功"));
        LoginUser loginUser = (LoginUser) authentication.getPrincipal();
        recordLoginInfo(loginUser);
        return tokenService.createToken(loginUser);
    }

    /** 退出登录：删除 Redis 中的登录状态 */
    public void logout(String token) {
        if (StringUtils.isNotBlank(token)) {
            tokenService.deleteToken(token);
        }
    }

    private void validateCaptcha(String username, String code, String uuid) {
        if (!captchaEnabled()) {
            return;
        }
        if (StringUtils.isBlank(uuid)) {
            throw new ServiceException("验证码已失效");
        }
        String verifyKey = CacheConstants.CAPTCHA_CODE_KEY + uuid;
        String captcha = redisCache.getCacheObject(verifyKey);
        redisCache.deleteObject(verifyKey);
        if (captcha == null) {
            AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.LOGIN_FAIL, "验证码已失效"));
            throw new ServiceException("验证码已失效");
        }
        if (!code.equalsIgnoreCase(captcha)) {
            AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.LOGIN_FAIL, "验证码错误"));
            throw new ServiceException("验证码错误");
        }
    }

    private void checkLocked(String username) {
        // Redis 序列化器对纯数字以文本存储，读取时无 @class 包装会被还原为 String，需防御性转换
        Integer count = Convert.toInt(redisCache.getCacheObject(CacheConstants.PWD_ERR_CNT_KEY + username));
        if (count != null && count >= maxRetryCount()) {
            AsyncManager.me().execute(AsyncFactory.recordLogininfor(username, Constants.LOGIN_FAIL,
                    "密码连续错误 " + count + " 次，账号已锁定"));
            throw new ServiceException("密码连续错误 " + count + " 次，账号已锁定，请 " + lockMinutes() + " 分钟后重试");
        }
    }

    private void increaseFailure(String username) {
        String key = CacheConstants.PWD_ERR_CNT_KEY + username;
        Integer count = Convert.toInt(redisCache.getCacheObject(key));
        int next = count == null ? 1 : count + 1;
        redisCache.setCacheObject(key, next, lockMinutes(), TimeUnit.MINUTES);
    }

    private void clearFailure(String username) {
        redisCache.deleteObject(CacheConstants.PWD_ERR_CNT_KEY + username);
    }

    private void recordLoginInfo(LoginUser loginUser) {
        userService.updateLoginInfo(loginUser.getUserId(), loginUser.getIpaddr());
    }

    /** 是否启用验证码（默认启用） */
    public boolean captchaEnabled() {
        String value = configService.selectConfigValueByKey(CAPTCHA_ENABLED_KEY);
        return !"false".equalsIgnoreCase(value);
    }

    private int maxRetryCount() {
        return Convert.toInt(configService.selectConfigValueByKey(MAX_RETRY_COUNT_KEY), DEFAULT_MAX_RETRY_COUNT);
    }

    private int lockMinutes() {
        return Convert.toInt(configService.selectConfigValueByKey(LOCK_TIME_KEY), DEFAULT_LOCK_MINUTES);
    }
}