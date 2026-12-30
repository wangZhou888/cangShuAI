package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.domain.AiToolCallLog;
import com.cangshu.ai.enums.CallLogStatus;
import com.cangshu.ai.mapper.AiToolCallLogMapper;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.time.LocalDateTime;

/**
 * 工具调用记账：在 {@link ToolInvoker} 的异常兜底之上，为每次工具执行落一条 ai_tool_call_log 明细
 * （工具名、入参、耗时、成败、返回摘要），使「某工具今天被调了多少次、平均多慢、失败在哪」可查询。
 * <p>落库所需身份信息全部取自 {@link AiToolContext}——工具在模型 SDK 回调线程执行，
 * 那里没有 SecurityContext，既不能现取登录人，也不能走带数据隔离的 service 层，故直接走 Mapper。
 * 明细写入失败只记应用日志，绝不打断本轮回答：工具结果已经拿到，模型还要继续用它。
 */
@Slf4j
@Component
public class ToolCallRecorder {

    /** 入参/摘要/报错的落库截断长度，需不超过 ai_tool_call_log 对应列宽 */
    private static final int ARGS_MAX_LENGTH = 2000;
    private static final int RESULT_MAX_LENGTH = 1000;
    private static final int MESSAGE_MAX_LENGTH = 1000;

    private final AiToolCallLogMapper toolCallLogMapper;

    public ToolCallRecorder(AiToolCallLogMapper toolCallLogMapper) {
        this.toolCallLogMapper = toolCallLogMapper;
    }

    /**
     * 执行工具并落明细，返回给模型的结果 JSON 原样透出
     */
    public String invoke(AgentTool tool, String toolName, String argumentsJson, AiToolContext context) {
        long start = System.currentTimeMillis();
        String output = ToolInvoker.invoke(tool, toolName, argumentsJson, context);
        int costTime = (int) (System.currentTimeMillis() - start);
        save(toolName, argumentsJson, output, costTime, context);
        return output;
    }

    /**
     * 成败判定按工具返回约定（见 {@link ToolInvoker#isFailure}）：success=false 记失败并摘出 message；
     * 非 JSON 返回（工具直接回纯文本）视为成功，摘要即原文。
     */
    private void save(String toolName, String argumentsJson, String output, int costTime, AiToolContext context) {
        String name = StringUtils.defaultIfBlank(toolName, "unknown");
        try {
            boolean failure = ToolInvoker.isFailure(output);
            AiToolCallLog row = new AiToolCallLog();
            row.setRequestId(context == null ? null : context.requestId());
            row.setConversationId(context == null ? null : context.conversationId());
            row.setUserId(context == null ? null : context.userId());
            row.setToolName(name);
            row.setArguments(StringUtils.substring(argumentsJson, 0, ARGS_MAX_LENGTH));
            row.setResultChars(output == null ? 0 : output.length());
            row.setResultExcerpt(StringUtils.substring(output, 0, RESULT_MAX_LENGTH));
            row.setCostTime(costTime);
            row.setStatus((failure ? CallLogStatus.FAIL : CallLogStatus.SUCCESS).getCode());
            row.setErrorMsg(failure
                    ? StringUtils.substring(failMessage(parseJsonOrNull(output), output), 0, MESSAGE_MAX_LENGTH)
                    : null);
            row.setCreateBy("ai-gateway");
            row.setCreateTime(LocalDateTime.now());
            toolCallLogMapper.insertSelective(row);
        } catch (RuntimeException e) {
            log.error("[AI网关] 工具调用明细写入失败 tool={}, requestId={}", name,
                    context == null ? null : context.requestId(), e);
        }
    }

    /** 失败信息优先取工具返回的 message，纯文本返回或无 message 时退回收到的原文 */
    private static String failMessage(JsonNode root, String output) {
        String message = root == null ? null : root.path("message").asString(null);
        if (StringUtils.isNotBlank(message)) {
            return message;
        }
        return StringUtils.isBlank(output) ? "工具未返回内容" : "工具返回异常内容：" + output;
    }

    private static JsonNode parseJsonOrNull(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        try {
            return JsonUtils.getMapper().readTree(text);
        } catch (Exception e) {
            return null;
        }
    }
}
