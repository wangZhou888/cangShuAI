package com.cangshu.framework.security;

import com.cangshu.common.utils.StringUtils;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 启动期密钥校验：签名密钥只允许从环境注入。缺失、过短或仍是仓库内公开过的占位值时直接终止启动，
 * 避免服务在无人察觉的情况下用可预测密钥签发令牌——那等于任何人都能伪造合法签名。
 */
@Component
public class SecretBootstrapValidator {

    /** HS256 密钥长度下限（字节）：低于 SHA-256 分组长度即自降强度 */
    private static final int MIN_SECRET_LENGTH = 32;

    /** 曾提交进仓库/代码的公开占位值，逐字拒绝（这些值已等同泄露） */
    private static final String[] KNOWN_PLACEHOLDER_SECRETS = {
            "cangshu-ai-jwt-secret-change-me-in-production-0123456789",
            "cangshu-ai-default-secret-please-change"
    };

    @Value("${token.secret:}")
    private String secret;

    @PostConstruct
    public void validate() {
        if (StringUtils.isBlank(secret)) {
            throw new IllegalStateException(
                    "token.secret 未配置：请通过环境变量 TOKEN_SECRET 注入签名密钥（生成：openssl rand -base64 48）");
        }
        if (secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("token.secret 长度不足 " + MIN_SECRET_LENGTH
                    + " 字符（当前 " + secret.length() + "），HS256 密钥过短可被暴力穷举");
        }
        for (String placeholder : KNOWN_PLACEHOLDER_SECRETS) {
            if (placeholder.equals(secret)) {
                throw new IllegalStateException(
                        "token.secret 仍是仓库内公开过的占位值，必须替换为环境注入的随机密钥");
            }
        }
    }
}
