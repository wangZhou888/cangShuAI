package com.cangshu.quartz.service.impl;

import com.cangshu.common.constant.ScheduleConstants;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SpringUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.quartz.domain.SysJob;
import com.cangshu.quartz.domain.table.SysJobTableDef;
import com.cangshu.quartz.mapper.SysJobMapper;
import com.cangshu.quartz.service.ISysJobService;
import com.cangshu.quartz.util.CronUtils;
import com.cangshu.quartz.util.JobInvokeUtil;
import com.cangshu.quartz.util.ScheduleUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.quartz.Scheduler;
import org.quartz.SchedulerException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * 定时任务业务实现。
 */
@Slf4j
@Service
public class SysJobServiceImpl implements ISysJobService {

    @Autowired
    private Scheduler scheduler;

    @Autowired
    private SysJobMapper jobMapper;

    /** 启动时加载全部任务到调度器 */
    @PostConstruct
    public void init() {
        try {
            List<SysJob> jobList = selectJobList(new SysJob());
            for (SysJob job : jobList) {
                ScheduleUtils.createScheduleJob(scheduler, job);
            }
            log.info("初始化定时任务 {} 个", jobList.size());
        } catch (Exception e) {
            log.error("初始化定时任务失败", e);
        }
    }

    @Override
    public Page<SysJob> selectJobPage(SysJob job, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(job);
        QueryUtils.applyOrderBy(query, pageQuery, SysJobTableDef.SYS_JOB.JOB_ID, true);
        return jobMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysJob> selectJobList(SysJob job) {
        QueryWrapper query = buildQuery(job);
        query.orderBy(SysJobTableDef.SYS_JOB.JOB_ID, true);
        return jobMapper.selectListByQuery(query);
    }

    @Override
    public SysJob selectJobById(Long jobId) {
        return jobMapper.selectOneById(jobId);
    }

    @Override
    public boolean insertJob(SysJob job) {
        checkCronExpressionIsValid(job);
        checkInvokeTarget(job);
        AuditUtils.fillCreate(job);
        boolean result = jobMapper.insertSelective(job) > 0;
        if (result) {
            createScheduleJob(job);
        }
        return result;
    }

    @Override
    public boolean updateJob(SysJob job) {
        SysJob old = jobMapper.selectOneById(job.getJobId());
        if (old == null) {
            throw new ServiceException("任务不存在");
        }
        checkCronExpressionIsValid(job);
        checkInvokeTarget(job);
        AuditUtils.fillUpdate(job);
        boolean result = jobMapper.update(job, true) > 0;
        if (result) {
            updateSchedulerJob(job);
        }
        return result;
    }

    @Override
    public boolean deleteJobByIds(Long[] jobIds) {
        for (Long jobId : jobIds) {
            SysJob job = jobMapper.selectOneById(jobId);
            if (job == null) {
                continue;
            }
            try {
                ScheduleUtils.deleteScheduleJob(scheduler, jobId, job.getJobGroup());
            } catch (SchedulerException e) {
                throw new ServiceException("删除任务调度失败：" + e.getMessage(), e);
            }
            jobMapper.deleteById(jobId);
        }
        return true;
    }

    @Override
    public boolean changeStatus(SysJob job) {
        SysJob old = jobMapper.selectOneById(job.getJobId());
        if (old == null) {
            throw new ServiceException("任务不存在");
        }
        String status = job.getStatus();
        if (!ScheduleConstants.Status.NORMAL.getValue().equals(status)
                && !ScheduleConstants.Status.PAUSE.getValue().equals(status)) {
            throw new ServiceException("任务状态非法：" + status);
        }
        SysJob update = new SysJob();
        update.setJobId(job.getJobId());
        update.setStatus(status);
        AuditUtils.fillUpdate(update);
        boolean result = jobMapper.update(update, true) > 0;
        if (result) {
            old.setStatus(status);
            try {
                if (ScheduleConstants.Status.NORMAL.getValue().equals(status)) {
                    ScheduleUtils.resumeJob(scheduler, old.getJobId(), old.getJobGroup());
                } else if (ScheduleConstants.Status.PAUSE.getValue().equals(status)) {
                    ScheduleUtils.pauseJob(scheduler, old.getJobId(), old.getJobGroup());
                }
            } catch (SchedulerException e) {
                throw new ServiceException("切换任务状态失败：" + e.getMessage(), e);
            }
        }
        return result;
    }

    @Override
    public boolean run(SysJob job) {
        SysJob scheduled = jobMapper.selectOneById(job.getJobId());
        if (scheduled == null) {
            throw new ServiceException("任务不存在");
        }
        try {
            ScheduleUtils.run(scheduler, scheduled);
        } catch (SchedulerException e) {
            throw new ServiceException("立即执行任务失败：" + e.getMessage(), e);
        }
        return true;
    }

    @Override
    public void checkCronExpressionIsValid(SysJob job) {
        String cron = job.getCronExpression();
        if (StringUtils.isBlank(cron) || !CronUtils.isValid(cron)) {
            throw new ServiceException("cron 表达式不正确：" + CronUtils.getInvalidMessage(cron));
        }
    }

    @Override
    public void checkInvokeTarget(SysJob job) {
        ScheduleUtils.validateInvokeTarget(job);
        String invokeTarget = job.getInvokeTarget();
        String beanName = JobInvokeUtil.getBeanName(invokeTarget);
        String methodName = JobInvokeUtil.getMethodName(invokeTarget);
        Class<?> clazz;
        if (JobInvokeUtil.isValidClassName(beanName)) {
            try {
                clazz = Class.forName(beanName);
            } catch (ClassNotFoundException e) {
                throw new ServiceException("调用目标类不存在：" + beanName, e);
            }
        } else {
            try {
                clazz = SpringUtils.getBean(beanName).getClass();
            } catch (Exception e) {
                throw new ServiceException("调用目标 Bean 不存在：" + beanName, e);
            }
        }
        List<Object[]> params = JobInvokeUtil.getMethodParams(invokeTarget);
        int paramCount = params == null ? 0 : params.size();
        boolean exists = Arrays.stream(clazz.getMethods())
                .anyMatch(method -> method.getName().equals(methodName) && method.getParameterCount() == paramCount);
        if (!exists) {
            throw new ServiceException("调用目标方法不存在：" + methodName);
        }
    }

    @Override
    public List<String> recentTriggerTime(String cron) {
        if (StringUtils.isBlank(cron) || !CronUtils.isValid(cron)) {
            throw new ServiceException("cron 表达式不正确");
        }
        return CronUtils.getRecentTriggerTime(cron);
    }

    private void createScheduleJob(SysJob job) {
        try {
            ScheduleUtils.createScheduleJob(scheduler, job);
        } catch (SchedulerException e) {
            throw new ServiceException("创建任务调度失败：" + e.getMessage(), e);
        }
    }

    private void updateSchedulerJob(SysJob job) {
        try {
            ScheduleUtils.updateSchedulerJob(scheduler, job);
        } catch (SchedulerException e) {
            throw new ServiceException("更新任务调度失败：" + e.getMessage(), e);
        }
    }

    private QueryWrapper buildQuery(SysJob job) {
        SysJobTableDef table = SysJobTableDef.SYS_JOB;
        return QueryWrapper.create()
                .where(table.JOB_NAME.like(job.getJobName()).when(StringUtils.isNotBlank(job.getJobName())))
                .and(table.JOB_GROUP.eq(job.getJobGroup()).when(StringUtils.isNotBlank(job.getJobGroup())))
                .and(table.STATUS.eq(job.getStatus()).when(StringUtils.isNotBlank(job.getStatus())));
    }
}