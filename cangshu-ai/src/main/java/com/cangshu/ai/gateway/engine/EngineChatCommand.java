package com.cangshu.ai.gateway.engine;

import com.cangshu.ai.gateway.tool.AgentTool;
import com.cangshu.ai.gateway.tool.AiToolContext;
import dev.langchain4j.data.message.ChatMessage;

import java.util.List;

/**
 * 引擎调用指令：网关解析路由与会话记忆后下发的单次模型调用参数。
 * messages 为完整待发送消息列表（system + 历史窗口 + 本轮 user），
 * 直接使用 LangChain4j 消息体系，适配器无需再做转换。
 * tools/toolContext 为 agent 工具调用参数：tools 为空即纯对话，
 * toolContext 为编排层在登录线程捕获的当前登录人信息，随工具回调透传。
 *
 * @param baseUrl        厂商接口基础地址（OpenAI 兼容）
 * @param apiKey         解密后的 API Key 明文（仅内存态，绝不落日志、不回前端）
 * @param modelCode      调用参数model值
 * @param requestId      本次网关调用链路ID（仅用于日志与取消留痕，不参与客户端缓存指纹）
 * @param messages       待发送的完整消息列表
 * @param temperature    采样温度（可为空，空则取模型默认温度）
 * @param maxTokens      最大生成token（可为空）
 * @param reasoningEffort 思考强度档位（可为空，空则完全不带该字段交由模型默认；厂商取值不一致，原样透传不做映射）
 * @param timeoutSeconds 调用超时秒数
 * @param tools          本轮下发的 agent 工具（可为空）
 * @param toolContext    工具执行所需的登录人上下文（tools 非空时提供）
 * @param modelType      模型类型，用于区分对话与文生图接口
 * @param vendorCode     厂商标识（用于区分本地部署与第三方 API 的行为开关，如截断自动续写白名单）
 */
public record EngineChatCommand(String baseUrl,
                                String apiKey,
                                String modelCode,
                                String requestId,
                                List<ChatMessage> messages,
                                Double temperature,
                                Integer maxTokens,
                                String reasoningEffort,
                                int timeoutSeconds,
                                List<AgentTool> tools,
                                AiToolContext toolContext,
                                String modelType,
                                String vendorCode) {

    public boolean hasTools() {
        return tools != null && !tools.isEmpty();
    }
}
