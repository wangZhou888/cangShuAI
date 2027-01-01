package com.cangshu.framework.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 签名密钥启动期校验：宁可起不来，也不用可预测的密钥签发令牌。
 */
class SecretBootstrapValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "short-secret", "cangshu-ai-jwt-secret-change-me-in-production-0123456789",
            "cangshu-ai-default-secret-please-change"})
    void rejectsMissingShortOrKnownPlaceholderSecret(String secret) {
        SecretBootstrapValidator validator = new SecretBootstrapValidator();
        ReflectionTestUtils.setField(validator, "secret", secret);
        IllegalStateException e = assertThrows(IllegalStateException.class, validator::validate);
        // 报错只给原因，不回显密钥原值（日志会留档）
        assertTrue(secret.isBlank() || !e.getMessage().contains(secret));
    }

    @Test
    void acceptsExternalRandomSecret() {
        SecretBootstrapValidator validator = new SecretBootstrapValidator();
        ReflectionTestUtils.setField(validator, "secret", "kR3v!aAl-9xf20ms7dqeu91122334455");
        assertDoesNotThrow(validator::validate);
    }
}
