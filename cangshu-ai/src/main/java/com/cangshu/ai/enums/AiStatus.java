package com.cangshu.ai.enums;

import lombok.Getter;

/**
 * AI 厂商/模型通用状态枚举（ai_vendor.status / ai_model.status）。
 * 列名与状态值唯一可信来源，杜绝 "0"/"1" 字面量散落。
 */
@Getter
public enum AiStatus {

    /** 停用 */
    DISABLED("0", "停用"),
    /** 正常 */
    ENABLED("1", "正常");

    private final String code;
    private final String desc;

    AiStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /** 判断状态串是否等于本枚举值（空安全） */
    public boolean matches(String status) {
        return this.code.equals(status);
    }
}
