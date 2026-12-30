package com.cangshu.ai.enums;

import lombok.Getter;

import java.util.Optional;

/**
 * 会话消息角色枚举（ai_message.msg_role）。
 * 角色码与 LangChain4j 消息类型的映射单一来源。
 */
@Getter
public enum ChatRole {

    /** 系统消息 */
    SYSTEM("system"),
    /** 用户消息 */
    USER("user"),
    /** 助手消息 */
    ASSISTANT("assistant"),
    /** 工具消息 */
    TOOL("tool");

    private final String code;

    ChatRole(String code) {
        this.code = code;
    }

    /** 按角色码解析（大小写不敏感） */
    public static Optional<ChatRole> of(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        for (ChatRole role : values()) {
            if (role.code.equalsIgnoreCase(code)) {
                return Optional.of(role);
            }
        }
        return Optional.empty();
    }
}
