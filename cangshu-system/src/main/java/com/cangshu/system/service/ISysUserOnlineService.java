package com.cangshu.system.service;

import com.cangshu.common.core.domain.model.LoginUser;

import java.util.List;

/**
 * 在线用户业务接口（数据来源于 Redis 登录缓存）。
 */
public interface ISysUserOnlineService {

    /** 按条件过滤在线用户（ipaddr / userName 模糊匹配） */
    List<LoginUser> selectOnlineUserList(String ipaddr, String userName);
}