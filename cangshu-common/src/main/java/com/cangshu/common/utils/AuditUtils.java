package com.cangshu.common.utils;

import com.cangshu.common.core.domain.BaseEntity;

import java.time.LocalDateTime;

/**
 * 审计字段填充：createBy/createTime/updateBy/updateTime。
 */
public final class AuditUtils {

    private static final String SYSTEM_USER = "system";

    private AuditUtils() {
    }

    public static void fillCreate(BaseEntity entity) {
        String username = currentUsername();
        LocalDateTime now = LocalDateTime.now();
        entity.setCreateBy(username);
        entity.setCreateTime(now);
        entity.setUpdateBy(username);
        entity.setUpdateTime(now);
    }

    public static void fillUpdate(BaseEntity entity) {
        entity.setUpdateBy(currentUsername());
        entity.setUpdateTime(LocalDateTime.now());
    }

    private static String currentUsername() {
        try {
            return SecurityUtils.getUsername();
        } catch (RuntimeException e) {
            return SYSTEM_USER;
        }
    }
}