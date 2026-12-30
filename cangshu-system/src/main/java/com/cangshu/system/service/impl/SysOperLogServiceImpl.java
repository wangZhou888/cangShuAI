package com.cangshu.system.service.impl;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysOperLog;
import com.cangshu.system.domain.table.SysOperLogTableDef;
import com.cangshu.system.mapper.SysOperLogMapper;
import com.cangshu.system.service.ISysOperLogService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 操作日志业务实现。
 */
@Slf4j
@Service
public class SysOperLogServiceImpl implements ISysOperLogService {

    @Autowired
    private SysOperLogMapper operLogMapper;

    @Override
    public boolean insertOperLog(SysOperLog operLog) {
        return operLogMapper.insertSelective(operLog) > 0;
    }

    @Override
    public Page<SysOperLog> selectOperLogPage(SysOperLog operLog, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(operLog);
        QueryUtils.applyOrderBy(query, pageQuery, SysOperLogTableDef.SYS_OPER_LOG.OPER_ID, false);
        return operLogMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysOperLog> selectOperLogList(SysOperLog operLog) {
        QueryWrapper query = buildQuery(operLog);
        query.orderBy(SysOperLogTableDef.SYS_OPER_LOG.OPER_ID, false);
        return operLogMapper.selectListByQuery(query);
    }

    @Override
    public SysOperLog selectOperLogById(Long operId) {
        return operLogMapper.selectOneById(operId);
    }

    @Override
    public boolean deleteOperLogByIds(Long[] operIds) {
        operLogMapper.deleteBatchByIds(java.util.Arrays.asList(operIds));
        return true;
    }

    @Override
    public void cleanOperLog() {
        operLogMapper.deleteByQuery(QueryWrapper.create().where("1 = 1"));
    }

    private QueryWrapper buildQuery(SysOperLog operLog) {
        SysOperLogTableDef table = SysOperLogTableDef.SYS_OPER_LOG;
        QueryWrapper query = QueryWrapper.create()
                .where(table.TITLE.like(operLog.getTitle()).when(StringUtils.isNotBlank(operLog.getTitle())))
                .and(table.OPER_NAME.like(operLog.getOperName()).when(StringUtils.isNotBlank(operLog.getOperName())))
                .and(table.BUSINESS_TYPE.eq(operLog.getBusinessType()).when(operLog.getBusinessType() != null))
                .and(table.STATUS.eq(operLog.getStatus()).when(operLog.getStatus() != null))
                .and(table.OPER_IP.like(operLog.getOperIp()).when(StringUtils.isNotBlank(operLog.getOperIp())));
        QueryUtils.applyDateRange(query, table.OPER_TIME, operLog.getParams());
        return query;
    }
}