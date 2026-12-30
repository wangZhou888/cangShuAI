package com.cangshu.quartz.util;

import com.cangshu.quartz.domain.SysJob;
import org.quartz.JobExecutionContext;

/**
 * 并发执行的任务。
 */
public class QuartzJobExecution extends AbstractQuartzJob {

    @Override
    protected void doExecute(JobExecutionContext context, SysJob sysJob) throws Exception {
        JobInvokeUtil.invokeMethod(sysJob);
    }
}