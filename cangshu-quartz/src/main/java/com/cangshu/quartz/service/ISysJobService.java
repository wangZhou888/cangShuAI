package com.cangshu.quartz.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.quartz.domain.SysJob;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 定时任务业务接口。
 */
public interface ISysJobService {

    Page<SysJob> selectJobPage(SysJob job, PageQuery pageQuery);

    List<SysJob> selectJobList(SysJob job);

    SysJob selectJobById(Long jobId);

    boolean insertJob(SysJob job);

    boolean updateJob(SysJob job);

    boolean deleteJobByIds(Long[] jobIds);

    /** 修改任务状态（暂停/恢复） */
    boolean changeStatus(SysJob job);

    /** 立即执行一次 */
    boolean run(SysJob job);

    void checkCronExpressionIsValid(SysJob job);

    void checkInvokeTarget(SysJob job);

    /** 最近 10 次触发时间 */
    List<String> recentTriggerTime(String cron);
}