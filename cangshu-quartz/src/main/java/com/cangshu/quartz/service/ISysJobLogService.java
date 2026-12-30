package com.cangshu.quartz.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.quartz.domain.SysJobLog;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 定时任务日志业务接口。
 */
public interface ISysJobLogService {

    Page<SysJobLog> selectJobLogPage(SysJobLog jobLog, PageQuery pageQuery);

    List<SysJobLog> selectJobLogList(SysJobLog jobLog);

    SysJobLog selectJobLogById(Long jobLogId);

    boolean addJobLog(SysJobLog jobLog);

    boolean deleteJobLogByIds(Long[] jobLogIds);

    void cleanJobLog();
}