package com.cangshu.quartz.util;

import com.cangshu.common.constant.Constants;
import com.cangshu.common.constant.ScheduleConstants;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.quartz.domain.SysJob;
import org.quartz.CronScheduleBuilder;
import org.quartz.CronTrigger;
import org.quartz.Job;
import org.quartz.JobBuilder;
import org.quartz.JobDetail;
import org.quartz.JobKey;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.quartz.TriggerBuilder;
import org.quartz.TriggerKey;

import java.util.Arrays;

/**
 * 调度工具：任务创建、更新、暂停、恢复、触发与删除。
 */
public final class ScheduleUtils {

    private ScheduleUtils() {
    }

    public static JobKey getJobKey(Long jobId, String jobGroup) {
        return JobKey.jobKey(String.valueOf(jobId), jobGroup);
    }

    public static TriggerKey getTriggerKey(Long jobId, String jobGroup) {
        return TriggerKey.triggerKey(String.valueOf(jobId), jobGroup);
    }

    /** 并发/非并发任务类选择 */
    public static Class<? extends Job> getQuartzJobClass(SysJob sysJob) {
        boolean isConcurrent = "0".equals(sysJob.getConcurrent());
        return isConcurrent ? QuartzJobExecution.class : QuartzDisallowConcurrentExecution.class;
    }

    /** 创建调度任务 */
    public static void createScheduleJob(Scheduler scheduler, SysJob job) throws SchedulerException {
        Class<? extends Job> jobClass = getQuartzJobClass(job);
        Long jobId = job.getJobId();
        String jobGroup = job.getJobGroup();
        JobDetail jobDetail = JobBuilder.newJob(jobClass)
                .withIdentity(getJobKey(jobId, jobGroup))
                .build();
        CronScheduleBuilder cronScheduleBuilder = CronScheduleBuilder.cronSchedule(job.getCronExpression());
        cronScheduleBuilder = handleCronScheduleMisfirePolicy(job, cronScheduleBuilder);
        CronTrigger trigger = TriggerBuilder.newTrigger()
                .withIdentity(getTriggerKey(jobId, jobGroup))
                .withSchedule(cronScheduleBuilder)
                .build();
        jobDetail.getJobDataMap().put(ScheduleConstants.TASK_PROPERTIES, job.getInvokeTarget());
        jobDetail.getJobDataMap().put(ScheduleConstants.TASK_JOB_NAME, job.getJobName());
        if (scheduler.checkExists(getJobKey(jobId, jobGroup))) {
            scheduler.deleteJob(getJobKey(jobId, jobGroup));
        }
        scheduler.scheduleJob(jobDetail, trigger);
        if (ScheduleConstants.Status.PAUSE.getValue().equals(job.getStatus())) {
            scheduler.pauseJob(getJobKey(jobId, jobGroup));
        }
    }

    /** 更新调度任务（重建） */
    public static void updateSchedulerJob(Scheduler scheduler, SysJob job) throws SchedulerException {
        JobKey jobKey = getJobKey(job.getJobId(), job.getJobGroup());
        if (scheduler.checkExists(jobKey)) {
            scheduler.deleteJob(jobKey);
        }
        createScheduleJob(scheduler, job);
    }

    public static void pauseJob(Scheduler scheduler, Long jobId, String jobGroup) throws SchedulerException {
        scheduler.pauseJob(getJobKey(jobId, jobGroup));
    }

    public static void resumeJob(Scheduler scheduler, Long jobId, String jobGroup) throws SchedulerException {
        scheduler.resumeJob(getJobKey(jobId, jobGroup));
    }

    /** 立即执行一次 */
    public static void run(Scheduler scheduler, SysJob job) throws SchedulerException {
        JobKey jobKey = getJobKey(job.getJobId(), job.getJobGroup());
        scheduler.triggerJob(jobKey);
    }

    public static void deleteScheduleJob(Scheduler scheduler, Long jobId, String jobGroup) throws SchedulerException {
        scheduler.deleteJob(getJobKey(jobId, jobGroup));
    }

    /** misfire 策略 */
    private static CronScheduleBuilder handleCronScheduleMisfirePolicy(SysJob job, CronScheduleBuilder cb) {
        return switch (StringUtils.defaultString(job.getMisfirePolicy(), ScheduleConstants.MISFIRE_DEFAULT)) {
            case ScheduleConstants.MISFIRE_IGNORE_MISFIRES -> cb.withMisfireHandlingInstructionIgnoreMisfires();
            case ScheduleConstants.MISFIRE_FIRE_AND_PROCEED -> cb.withMisfireHandlingInstructionFireAndProceed();
            case ScheduleConstants.MISFIRE_DO_NOTHING -> cb.withMisfireHandlingInstructionDoNothing();
            default -> cb;
        };
    }

    /** 校验调用目标是否合法：黑名单 + 全限定类名白名单包 */
    public static void validateInvokeTarget(SysJob job) {
        String invokeTarget = job.getInvokeTarget();
        if (StringUtils.isBlank(invokeTarget)) {
            throw new ServiceException("调用目标不能为空");
        }
        for (String invalid : Constants.JOB_ERROR_STR) {
            if (invokeTarget.contains(invalid)) {
                throw new ServiceException("调用目标包含非法字符串：" + invalid);
            }
        }
        String beanName = JobInvokeUtil.getBeanName(invokeTarget);
        if (JobInvokeUtil.isValidClassName(beanName)
                && Arrays.stream(Constants.JOB_WHITELIST_STR).noneMatch(beanName::startsWith)) {
            throw new ServiceException("调用目标不在允许的包内：" + beanName);
        }
    }
}