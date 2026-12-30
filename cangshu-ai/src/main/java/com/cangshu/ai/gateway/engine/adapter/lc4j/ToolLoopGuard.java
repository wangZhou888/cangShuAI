package com.cangshu.ai.gateway.engine.adapter.lc4j;

import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.tool.ToolInvoker;
import com.cangshu.common.utils.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * 工具循环的空转止损，同步与流式两条循环共用：
 * <ol>
 *     <li>同一「工具名 + 归一化入参」只真正执行一次，后续重复改为回显上次结果的前一段并附停止提示，
 *     既省下外部接口配额，也让模型看见「这是重复调用」而不是又一份新数据；</li>
 *     <li>统计连续失败次数（任一成功即清零），重复或失败超过阈值就判定收口。</li>
 * </ol>
 * 入参只按「去掉全部空白」归一化：键序或转义写法不同会漏判，但漏判的代价只是多打一次接口，
 * 而做 JSON 规范化反而可能把两个不同的查询串误判成同一个、回错结果。
 * <p>实例必须随单次请求/单次订阅创建：适配器是单例，缓存进字段会跨会话串数据。
 */
final class ToolLoopGuard {

    /** 重复回填时回显的原文长度：够模型认出自己之前查到了什么，又不至于把整份结果再灌一遍 */
    private static final int REPEAT_ECHO_CHARS = 600;

    /** 重复调用回填给模型的附加说明，跟在截断回显之后 */
    private static final String REPEAT_NOTE = "【注意】该调用与之前完全相同，以上只是上次结果的前半段，"
            + "请勿重复调用；如需更多信息请更换查询条件，或直接基于已有结果回答。";

    /**
     * 轮次用尽时尚未执行的工具请求要回填的结果。不能留空：OpenAI 协议要求 assistant 消息里的
     * 每个 tool_call 都有对应的 tool 结果消息，缺一条无工具的收口请求就会被上游直接判 400。
     */
    static final String NOT_EXECUTED = "因工具调用轮次已达上限，本次调用未执行。";

    /** 收口轮注入的用户消息：停手 + 交代缺口，避免模型把「没调用工具」当成回答结束 */
    static final String CLOSE_OUT_INSTRUCTION = "请基于以上已获取的信息直接回答用户，不要再请求调用任何工具；"
            + "若信息不足以完整回答，请明确说明哪部分未能获取。";

    private final int maxRepeatCalls;
    private final int maxConsecutiveFailures;
    private final Map<String, String> outputs = new HashMap<>();
    private int repeatCalls;
    private int consecutiveFailures;

    ToolLoopGuard(AiGatewayProperties.Tools config) {
        this.maxRepeatCalls = Math.max(0, config.getMaxRepeatCalls());
        this.maxConsecutiveFailures = Math.max(1, config.getMaxConsecutiveFailures());
    }

    /** 命中重复返回上次的结果（由调用方经 {@link #repeatOutput} 回填），未命中返回 null 表示需要真正执行 */
    String cachedOutput(String toolName, String argumentsJson) {
        String cached = outputs.get(key(toolName, argumentsJson));
        if (cached != null) {
            repeatCalls++;
        }
        return cached;
    }

    /** 记录一次真实执行的结果，供后续重复调用复用，并累计连续失败次数 */
    void recordOutput(String toolName, String argumentsJson, String output) {
        outputs.put(key(toolName, argumentsJson), output);
        consecutiveFailures = ToolInvoker.isFailure(output) ? consecutiveFailures + 1 : 0;
    }

    /** 重复调用回填给模型的消息：截断回显上次结果 + 停止重复的提示（两次 tool_call 的 id 不同，模型认不出「上文」是哪条） */
    String repeatOutput(String cached) {
        return StringUtils.substring(cached, 0, REPEAT_ECHO_CHARS) + "\n\n" + REPEAT_NOTE;
    }

    /** 非 null 即表示该停止调用工具了，内容作为收口原因连同提示一起下发给模型 */
    String stopReason() {
        if (consecutiveFailures >= maxConsecutiveFailures) {
            return "工具调用已连续失败 " + consecutiveFailures + " 次。";
        }
        if (repeatCalls > maxRepeatCalls) {
            return "检测到第 " + repeatCalls + " 次重复的工具调用。";
        }
        return null;
    }

    private static String key(String toolName, String argumentsJson) {
        return toolName + '|' + (argumentsJson == null ? "" : argumentsJson.replaceAll("\\s+", ""));
    }
}
