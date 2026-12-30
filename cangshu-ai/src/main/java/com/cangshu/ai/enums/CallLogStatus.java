package com.cangshu.ai.enums;

import lombok.Getter;

/**
 * AI 调用日志结果状态枚举（ai_call_log.status）。
 */
@Getter
public enum CallLogStatus {

    /** 成功 */
    SUCCESS(1, "成功"),
    /** 失败 */
    FAIL(0, "失败");

    private final Integer code;
    private final String desc;

    CallLogStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
