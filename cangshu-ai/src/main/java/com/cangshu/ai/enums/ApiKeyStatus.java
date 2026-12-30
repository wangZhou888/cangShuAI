package com.cangshu.ai.enums;

import lombok.Getter;

/**
 * API 密钥状态枚举（ai_api_key.status）。
 */
@Getter
public enum ApiKeyStatus {

    /** 停用 */
    DISABLED("0", "停用"),
    /** 正常 */
    NORMAL("1", "正常"),
    /** 熔断禁用 */
    CIRCUIT_DISABLED("2", "熔断禁用");

    private final String code;
    private final String desc;

    ApiKeyStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /** 判断状态串是否等于本枚举值（空安全） */
    public boolean matches(String status) {
        return this.code.equals(status);
    }
}
