package com.cangshu.quartz.service.impl;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.quartz.domain.SysJobLog;
import com.cangshu.quartz.domain.table.SysJobLogTableDef;
import com.cangshu.quartz.mapper.SysJobLogMapper;
import com.cangshu.quartz.service.ISysJobLogService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 定时任务日志业务实现。
 */
@Service
public class SysJobLogServiceImpl implements ISysJobLogService {

    @Autowired
    private SysJobLogMapper jobLogMapper;

    @Override
    public Page<SysJobLog> selectJobLogPage(SysJobLog jobLog, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(jobLog);
        QueryUtils.applyOrderBy(query, pageQuery, SysJobLogTableDef.SYS_JOB_LOG.JOB_LOG_ID, true);
        return jobLogMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysJobLog> selectJobLogList(SysJobLog jobLog) {
        QueryWrapper query = buildQuery(jobLog);
        query.orderBy(SysJobLogTableDef.SYS_JOB_LOG.JOB_LOG_ID, true);
        return jobLogMapper.selectListByQuery(query);
    }

    @Override
    public SysJobLog selectJobLogById(Long jobLogId) {
        return jobLogMapper.selectOneById(jobLogId);
    }

    @Override
    public boolean addJobLog(SysJobLog jobLog) {
        return jobLogMapper.insertSelective(jobLog) > 0;
    }

    @Override
    public boolean deleteJobLogByIds(Long[] jobLogIds) {
        return jobLogMapper.deleteBatchByIds(List.of(jobLogIds)) > 0;
    }

    @Override
    public void cleanJobLog() {
        jobLogMapper.deleteByQuery(QueryWrapper.create());
    }

    private QueryWrapper buildQuery(SysJobLog jobLog) {
        SysJobLogTableDef table = SysJobLogTableDef.SYS_JOB_LOG;
        return QueryWrapper.create()
                .where(table.JOB_NAME.like(jobLog.getJobName()).when(StringUtils.isNotBlank(jobLog.getJobName())))
                .and(table.JOB_GROUP.eq(jobLog.getJobGroup()).when(StringUtils.isNotBlank(jobLog.getJobGroup())))
                .and(table.STATUS.eq(jobLog.getStatus()).when(StringUtils.isNotBlank(jobLog.getStatus())))
                .and(table.INVOKE_TARGET.like(jobLog.getInvokeTarget())
                        .when(StringUtils.isNotBlank(jobLog.getInvokeTarget())));
    }
}