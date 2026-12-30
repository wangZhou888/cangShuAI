package com.cangshu.ai.enums;

import lombok.Getter;

import java.util.Optional;

/**
 * AI 模型类型枚举（ai_model.model_type）。
 * gatewayChat 标记该类型是否可经网关对话链路调用。
 */
@Getter
public enum AiModelType {

    /** 对话 */
    CHAT("chat", true),
    /** 文本补全 */
    COMPLETION("completion", true),
    /** 推理 */
    REASONING("reasoning", true),
    /** 多模态 */
    MULTIMODAL("multimodal", true),
    /** 向量嵌入 */
    EMBEDDING("embedding", false),
    /** 重排序 */
    RERANK("rerank", false),
    /** 图片生成 */
    IMAGE("image", true),
    /** 视频生成 */
    VIDEO("video", false),
    /** 音频生成 */
    AUDIO("audio", false),
    /** 语音合成 */
    TTS("tts", false),
    /** 语音识别 */
    ASR("asr", false),
    /** 文字识别 */
    OCR("ocr", false),
    /** 翻译 */
    TRANSLATION("translation", false),
    /** 内容审核 */
    MODERATION("moderation", false);

    private final String code;
    /** 是否支持网关对话调用 */
    private final boolean gatewayChat;

    AiModelType(String code, boolean gatewayChat) {
        this.code = code;
        this.gatewayChat = gatewayChat;
    }

    /** 该类型码是否可走网关对话链路（未知类型一律拒绝） */
    public static boolean supportsGatewayChat(String code) {
        return of(code).map(AiModelType::isGatewayChat).orElse(false);
    }

    /** 按类型码解析（大小写不敏感），未识别返回空 */
    public static Optional<AiModelType> of(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        for (AiModelType type : values()) {
            if (type.code.equalsIgnoreCase(code)) {
                return Optional.of(type);
            }
        }
        return Optional.empty();
    }
}
