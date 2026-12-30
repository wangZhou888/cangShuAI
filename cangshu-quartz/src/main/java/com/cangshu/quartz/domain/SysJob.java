package com.cangshu.quartz.domain;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 定时任务实体 sys_job。
 */
@Getter
@Setter
@Schema(description = "定时任务")
@Table(value = "sys_job", mapperGenerateEnable = false)
public class SysJob extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "任务编号")
    @Excel(name = "任务编号", type = Excel.Type.EXPORT)
    private Long jobId;

    @NotBlank(message = "任务名称不能为空")
    @Size(max = 64, message = "任务名称长度不能超过64个字符")
    @Excel(name = "任务名称")
    @Schema(description = "任务名称")
    private String jobName;

    @Excel(name = "任务组名", readConverterExp = "DEFAULT=默认,SYSTEM=系统,OTHER=其它")
    @Schema(description = "任务组名（DEFAULT默认 SYSTEM系统 OTHER其它）")
    private String jobGroup;

    @NotBlank(message = "调用目标不能为空")
    @Size(max = 500, message = "调用目标长度不能超过500个字符")
    @Excel(name = "调用目标字符串")
    @Schema(description = "调用目标字符串")
    private String invokeTarget;

    @NotBlank(message = "cron表达式不能为空")
    @Size(max = 255, message = "cron表达式长度不能超过255个字符")
    @Excel(name = "cron执行表达式")
    @Schema(description = "cron执行表达式")
    private String cronExpression;

    /** 计划执行错误策略（1 立即执行 / 2 执行一次 / 3 放弃执行） */
    @Schema(description = "计划执行错误策略（1立即执行 2执行一次 3放弃执行）")
    private String misfirePolicy;

    /** 是否并发执行（0 允许 / 1 禁止） */
    @Schema(description = "是否并发执行（0允许 1禁止）")
    private String concurrent;

    /** 状态（0 正常 / 1 暂停） */
    @Schema(description = "状态（0正常 1暂停）")
    @Excel(name = "状态", readConverterExp = "0=正常,1=暂停")
    private String status;
}