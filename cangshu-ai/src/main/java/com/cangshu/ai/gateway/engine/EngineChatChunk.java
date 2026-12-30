package com.cangshu.ai.gateway.engine;

/**
 * 引擎流式调用增量块。
 * delta 与 thinking 是两条互不干扰的内容通道：正文走 delta，思考过程走 thinking。
 *
 * @param delta            本次增量文本（done 块为 null）
 * @param thinking         本次增量思考过程（非思考块为 null）
 * @param thinkingRound    思考所属的模型轮次（从 0 起，多轮工具调用会交替出现；非思考块为 null）
 * @param promptTokens     输入token（仅 done 块携带，引擎未返回时为空）
 * @param completionTokens 输出token（仅 done 块携带）
 * @param totalTokens      总token（仅 done 块携带）
 * @param done             是否为流末尾的用量汇总块
 * @param truncated        done 块专用：模型疑似未输出完整即停止（截断检测 + 自动续写仍未能补全）
 */
public record EngineChatChunk(String delta,
                              String thinking,
                              Integer thinkingRound,
                              Integer promptTokens,
                              Integer completionTokens,
                              Integer totalTokens,
                              boolean done,
                              boolean truncated) {

    /** 文本增量块 */
    public static EngineChatChunk delta(String text) {
        return new EngineChatChunk(text, null, null, null, null, null, false, false);
    }

    /** 思考增量块：round 为本次流式调用内的模型轮次，前端按轮次分段展示 */
    public static EngineChatChunk thinking(String text, int round) {
        return new EngineChatChunk(null, text, round, null, null, null, false, false);
    }

    /** 末尾用量汇总块 */
    public static EngineChatChunk done(Integer promptTokens, Integer completionTokens, Integer totalTokens) {
        return done(promptTokens, completionTokens, totalTokens, false);
    }

    /** 末尾用量汇总块（truncated=true 表示回答疑似被截断且自动续写未能补全） */
    public static EngineChatChunk done(Integer promptTokens, Integer completionTokens, Integer totalTokens,
                                       boolean truncated) {
        return new EngineChatChunk(null, null, null, promptTokens, completionTokens, totalTokens, true, truncated);
    }
}
