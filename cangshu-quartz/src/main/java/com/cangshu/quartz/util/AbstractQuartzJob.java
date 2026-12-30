package com.cangshu.quartz.util;

import com.cangshu.common.constant.ScheduleConstants;
import com.cangshu.common.utils.DateUtils;
import com.cangshu.common.utils.ExceptionUtil;
import com.cangshu.common.utils.SpringUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.quartz.domain.SysJob;
import com.cangshu.quartz.domain.SysJobLog;
import com.cangshu.quartz.service.ISysJobLogService;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Job;
import org.quartz.JobExecutionContext;
import org.quartz.JobExecutionException;
import org.quartz.JobKey;

/**
 * 任务执行基类：耗时统计 + 执行日志落库。
 */
@Slf4j
public abstract class AbstractQuartzJob implements Job {

    private static final ThreadLocal<Long> START_TIME = new ThreadLocal<>();

    private static final int MAX_MESSAGE_LENGTH = 2000;

    @Override
    public void execute(JobExecutionContext context) throws JobExecutionException {
        SysJob sysJob = buildSysJob(context);
        try {
            before(context, sysJob);
            doExecute(context, sysJob);
            after(context, sysJob, null);
        } catch (Exception e) {
            log.error("任务执行异常 - {}", sysJob.getJobName(), e);
            after(context, sysJob, e);
        }
    }

    private SysJob buildSysJob(JobExecutionContext context) {
        JobKey jobKey = context.getJobDetail().getKey();
        var dataMap = context.getJobDetail().getJobDataMap();
        SysJob sysJob = new SysJob();
        sysJob.setJobId(Long.valueOf(jobKey.getName()));
        sysJob.setJobGroup(jobKey.getGroup());
        sysJob.setJobName(dataMap.getString(ScheduleConstants.TASK_JOB_NAME));
        sysJob.setInvokeTarget(dataMap.getString(ScheduleConstants.TASK_PROPERTIES));
        return sysJob;
    }

    protected void before(JobExecutionContext context, SysJob sysJob) {
        START_TIME.set(System.currentTimeMillis());
    }

    protected void after(JobExecutionContext context, SysJob sysJob, Exception e) {
        Long startTime = START_TIME.get();
        START_TIME.remove();
        long costTime = startTime == null ? 0 : System.currentTimeMillis() - startTime;
        SysJobLog jobLog = new SysJobLog();
        jobLog.setJobName(sysJob.getJobName());
        jobLog.setJobGroup(sysJob.getJobGroup());
        jobLog.setInvokeTarget(sysJob.getInvokeTarget());
        jobLog.setJobMessage(sysJob.getJobName() + " 总共耗时：" + costTime + "毫秒");
        if (e != null) {
            jobLog.setStatus("1");
            jobLog.setExceptionInfo(StringUtils.substring(ExceptionUtil.getRootErrorMessage(e), 0, MAX_MESSAGE_LENGTH));
        } else {
            jobLog.setStatus("0");
        }
        jobLog.setCreateTime(DateUtils.now());
        try {
            SpringUtils.getBean(ISysJobLogService.class).addJobLog(jobLog);
        } catch (Exception ex) {
            log.error("记录任务日志失败 - {}", sysJob.getJobName(), ex);
        }
    }

    protected abstract void doExecute(JobExecutionContext context, SysJob sysJob) throws Exception;
}