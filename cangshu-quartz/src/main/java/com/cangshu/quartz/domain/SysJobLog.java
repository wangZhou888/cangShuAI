package com.cangshu.quartz.domain;

import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.annotation.Id;
import com.mybatisflex.annotation.KeyType;
import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

/**
 * 定时任务日志实体 sys_job_log。
 */
@Getter
@Setter
@Schema(description = "调度日志")
@Table(value = "sys_job_log", mapperGenerateEnable = false)
public class SysJobLog extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id(keyType = KeyType.Auto)
    @Schema(description = "日志ID")
    private Long jobLogId;

    @Schema(description = "任务名称")
    private String jobName;

    @Schema(description = "任务组名")
    private String jobGroup;

    @Schema(description = "调用目标字符串")
    private String invokeTarget;

    /** 日志信息 */
    @Schema(description = "日志信息")
    private String jobMessage;

    /** 执行状态（0 正常 / 1 失败） */
    @Schema(description = "执行状态（0正常 1失败）")
    private String status;

    /** 异常信息 */
    @Schema(description = "异常信息")
    private String exceptionInfo;
}