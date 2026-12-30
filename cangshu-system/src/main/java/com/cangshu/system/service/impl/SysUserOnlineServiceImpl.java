package com.cangshu.system.service.impl;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.service.ISysUserOnlineService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 在线用户业务实现（数据来源 Redis 登录缓存 login_tokens:*）。
 */
@Service
public class SysUserOnlineServiceImpl implements ISysUserOnlineService {

    @Autowired
    private RedisCache redisCache;

    @Override
    public List<LoginUser> selectOnlineUserList(String ipaddr, String userName) {
        Collection<String> keys = redisCache.keys(CacheConstants.LOGIN_TOKEN_KEY + "*");
        List<LoginUser> onlineUsers = new ArrayList<>();
        for (String key : keys) {
            Object cached = redisCache.getCacheObject(key);
            // 跳过空值与旧格式脏数据（反序列化得为 String）
            if (!(cached instanceof LoginUser loginUser)) {
                continue;
            }
            if (matches(ipaddr, loginUser.getIpaddr()) && matches(userName, loginUser.getUsername())) {
                onlineUsers.add(loginUser);
            }
        }
        onlineUsers.sort((a, b) -> {
            Long t1 = a.getLoginTime();
            Long t2 = b.getLoginTime();
            if (t1 == null && t2 == null) {
                return 0;
            }
            if (t1 == null) {
                return 1;
            }
            if (t2 == null) {
                return -1;
            }
            return t2.compareTo(t1);
        });
        return onlineUsers;
    }

    private boolean matches(String expected, String actual) {
        if (StringUtils.isBlank(expected)) {
            return true;
        }
        return actual != null && actual.contains(expected);
    }
}