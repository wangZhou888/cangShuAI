package com.cangshu.ai.domain;

import com.cangshu.common.annotation.Excel;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * AI工具调用明细实体 ai_tool_call_log。一次 agent 工具执行一行，按 requestId 关联 ai_call_log。
 * 不继承 BaseEntity（日志表无 update 审计字段，不做逻辑删除）。
 */
@Getter
@Setter
@Schema(description = "AI工具调用明细")
@Table(value = "ai_tool_call_log", mapperGenerateEnable = false)
public class AiToolCallLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键ID */
    @Id(keyType = KeyType.Auto)
    @Schema(description = "主键ID")
    private Long id;

    /** 链路traceId（对应 ai_call_log.request_id） */
    @Excel(name = "链路ID")
    @Schema(description = "链路traceId（对应 ai_call_log.request_id）")
    private String requestId;

    /** 会话ID */
    @Schema(description = "会话ID")
    private String conversationId;

    /** 触发用户ID */
    @Excel(name = "操作用户")
    @Schema(description = "操作用户ID")
    private Long userId;

    /** 工具名（AgentTool.name） */
    @Excel(name = "工具名")
    @Schema(description = "工具名")
    private String toolName;

    /** 工具入参JSON（超长截断） */
    @Schema(description = "工具入参JSON")
    private String arguments;

    /** 工具返回摘要（超长截断） */
    @Schema(description = "工具返回摘要")
    private String resultExcerpt;

    /** 工具返回原文字符数 */
    @Schema(description = "工具返回原文字符数")
    private Integer resultChars;

    /** 工具执行耗时ms */
    @Excel(name = "耗时(ms)")
    @Schema(description = "耗时ms")
    private Integer costTime;

    /** 状态（1成功 0失败） */
    @Excel(name = "状态", readConverterExp = "1=成功,0=失败")
    @Schema(description = "状态（1成功 0失败）")
    private Integer status;

    /** 失败信息 */
    @Excel(name = "报错信息")
    @Schema(description = "失败信息")
    private String errorMsg;

    /** 创建者 */
    @Schema(description = "创建者")
    private String createBy;

    /** 创建时间 */
    @Excel(name = "调用时间", dateFormat = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;
}
