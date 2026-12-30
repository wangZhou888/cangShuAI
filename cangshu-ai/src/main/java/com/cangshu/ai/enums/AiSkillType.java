package com.cangshu.ai.enums;

import lombok.Getter;

/**
 * AI 技能类型枚举（ai_skill.skill_type）。
 * prompt=纯系统提示词模板；rag=提示词+私有知识库（对话时检索相关片段注入上下文）。
 */
@Getter
public enum AiSkillType {

    /** 纯提示词技能 */
    PROMPT("prompt", "提示词"),
    /** 知识库检索增强技能 */
    RAG("rag", "知识库RAG");

    private final String code;
    private final String desc;

    AiSkillType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    /** 判断类型码是否等于本枚举值（空安全） */
    public boolean matches(String type) {
        return this.code.equals(type);
    }

    /** 类型码是否合法 */
    public static boolean isValid(String type) {
        for (AiSkillType value : values()) {
            if (value.code.equals(type)) {
                return true;
            }
        }
        return false;
    }
}
