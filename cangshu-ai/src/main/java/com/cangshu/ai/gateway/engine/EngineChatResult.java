package com.cangshu.ai.gateway.engine;

/**
 * 引擎调用结果。
 *
 * @param content           生成的文本内容
 * @param reasoning         思考过程（模型未思考时为空；多轮工具调用按轮次顺序拼接）
 * @param promptTokens      输入token（引擎未返回时为空）
 * @param completionTokens  输出token（引擎未返回时为空）
 * @param totalTokens       总token（引擎未返回时为空）
 */
public record EngineChatResult(String content,
                               String reasoning,
                               Integer promptTokens,
                               Integer completionTokens,
                               Integer totalTokens) {
}
