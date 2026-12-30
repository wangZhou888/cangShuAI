package com.cangshu.framework.security;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.constant.Constants;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.utils.IdUtils;
import com.cangshu.common.utils.IpUtils;
import com.cangshu.common.utils.ServletUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.common.utils.UserAgentUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 令牌服务：JWT 仅承载会话标识，LoginUser 缓存于 Redis，会话有效期由 Redis TTL 决定。
 * 每次请求滑动续期，令牌本身不含 exp，因此续期无需重新签发 JWT。
 */
@Component
public class TokenService {

    @Value("${token.header:Authorization}")
    private String header;

    @Value("${token.secret:cangshu-ai-default-secret-please-change}")
    private String secret;

    /** 令牌有效期（分钟），默认 2 小时 */
    @Value("${token.expire-time:120}")
    private long expireMinutes;

    @Autowired
    private RedisCache redisCache;

    /** 创建令牌：写入登录会话缓存并签发 JWT */
    public String createToken(LoginUser loginUser) {
        String uuid = IdUtils.simpleUUID();
        loginUser.setToken(uuid);
        setUserAgent(loginUser);
        long now = System.currentTimeMillis();
        loginUser.setLoginTime(now);
        loginUser.setExpireTime(now + expireMinutes * 60 * 1000);
        redisCache.setCacheObject(CacheConstants.LOGIN_TOKEN_KEY + uuid, loginUser, expireMinutes, TimeUnit.MINUTES);
        Map<String, Object> claims = new HashMap<>(2);
        claims.put(Constants.LOGIN_USER_KEY, uuid);
        claims.put("sub", loginUser.getUsername());
        return JwtUtils.create(secret, claims);
    }

    /** 滑动续期：每次请求把会话有效期重新拨回 expireMinutes（登录时间保持不变） */
    public void refreshToken(LoginUser loginUser) {
        loginUser.setExpireTime(System.currentTimeMillis() + expireMinutes * 60 * 1000);
        // 仅续 Redis TTL，不重写缓存值，避免每个请求重复序列化整个 LoginUser
        redisCache.expire(CacheConstants.LOGIN_TOKEN_KEY + loginUser.getToken(), expireMinutes, TimeUnit.MINUTES);
    }

    /** 回写登录状态缓存（保持原有过期时间不变，用于用户信息变更后的缓存同步） */
    public void setLoginUser(LoginUser loginUser) {
        long expireMillis = loginUser.getExpireTime() - System.currentTimeMillis();
        if (expireMillis <= 0) {
            expireMillis = expireMinutes * 60 * 1000;
        }
        redisCache.setCacheObject(CacheConstants.LOGIN_TOKEN_KEY + loginUser.getToken(),
                loginUser, expireMillis, TimeUnit.MILLISECONDS);
    }

    /** 从请求中解析登录用户（含签名校验，并每次请求滑动续期） */
    public LoginUser getLoginUser(HttpServletRequest request) {
        String token = getToken(request);
        JsonNode claims = JwtUtils.parse(token, secret);
        if (claims == null) {
            return null;
        }
        JsonNode keyNode = claims.get(Constants.LOGIN_USER_KEY);
        if (keyNode == null) {
            return null;
        }
        Object cached = redisCache.getCacheObject(CacheConstants.LOGIN_TOKEN_KEY + keyNode.asString());
        // 兼容旧格式脏数据（反序列化得为 String），视为会话失效重新登录
        if (!(cached instanceof LoginUser loginUser)) {
            return null;
        }
        refreshToken(loginUser);
        return loginUser;
    }

    /** 删除令牌（退出登录） */
    public void deleteToken(String token) {
        JsonNode claims = JwtUtils.parse(token, secret);
        if (claims != null && claims.get(Constants.LOGIN_USER_KEY) != null) {
            redisCache.deleteObject(CacheConstants.LOGIN_TOKEN_KEY + claims.get(Constants.LOGIN_USER_KEY).asString());
        }
    }

    /** 提取请求头中的令牌 */
    public String getToken(HttpServletRequest request) {
        String token = request.getHeader(header);
        if (StringUtils.isNotBlank(token) && token.startsWith(Constants.TOKEN_PREFIX)) {
            return token.substring(Constants.TOKEN_PREFIX.length()).trim();
        }
        return token;
    }

    /** 记录登录环境（浏览器 / 操作系统 / IP） */
    private void setUserAgent(LoginUser loginUser) {
        HttpServletRequest request = ServletUtils.getRequest();
        if (request == null) {
            return;
        }
        String userAgent = request.getHeader("User-Agent");
        loginUser.setIpaddr(IpUtils.getIpAddr(request));
        loginUser.setBrowser(UserAgentUtils.getBrowser(userAgent));
        loginUser.setOs(UserAgentUtils.getOs(userAgent));
    }
}