package com.cangshu.ai.gateway.tool;

import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;

/**
 * 工具执行的异常兜底策略：同步与流式两条工具循环共用（经 {@link ToolCallRecorder} 调用）。
 * 工具不存在或执行抛错都转为结构化错误 JSON 回填给模型（由模型决定如何回复用户），
 * 绝不因外部接口抖动中断整个会话或触发密钥 failover。
 * 本类只管「怎么把执行结果标准化」，耗时统计与明细落库在 {@link ToolCallRecorder}。
 */
@Slf4j
public final class ToolInvoker {

    private ToolInvoker() {
    }

    public static String invoke(AgentTool tool, String toolName, String argumentsJson, AiToolContext context) {
        if (tool == null) {
            return JsonUtils.toJsonString(Map.of("success", false, "message", "未注册的工具：" + toolName));
        }
        try {
            return tool.execute(StringUtils.isBlank(argumentsJson) ? "{}" : argumentsJson, context);
        } catch (Exception e) {
            log.warn("[AI网关] 工具执行失败 tool={}, error={}", toolName, e.getMessage());
            return "{\"success\":false,\"message\":\"工具执行失败："
                    + StringUtils.nvl(e.getMessage(), e.getClass().getSimpleName()).replace("\"", "'") + "\"}";
        }
    }

    /**
     * 工具返回是否判定为失败：与工具约定一致，只有显式 {@code success=false} 算失败，
     * 非 JSON 的纯文本返回和空返回都按成功处理（{@link ToolCallRecorder} 落库口径同源）。
     */
    public static boolean isFailure(String output) {
        if (StringUtils.isBlank(output)) {
            return false;
        }
        try {
            return !JsonUtils.getMapper().readTree(output).path("success").asBoolean(true);
        } catch (Exception e) {
            return false;
        }
    }
}
