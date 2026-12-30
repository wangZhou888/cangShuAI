package com.cangshu.ai.gateway.tool;

/**
 * 工具执行上下文：编排层在登录请求线程（resolveRoute）捕获的当前登录人信息与本次链路标识，
 * 随 EngineChatCommand 传递给引擎，工具执行时直接使用。
 * 切勿在工具执行回调线程内现取 SecurityContext——流式/SDK 回调线程无登录上下文。
 *
 * @param userId         当前登录用户ID
 * @param nickname       用户昵称（展示用）
 * @param loginIp        本次请求的真实 IP（随上下文字段透传，当前无工具消费）
 * @param requestId      本次网关调用链路ID（工具调用明细据此关联 ai_call_log）
 * @param conversationId 本次会话ID（工具调用明细的会话维度）
 */
public record AiToolContext(Long userId, String nickname, String loginIp,
                            String requestId, String conversationId) {
}
