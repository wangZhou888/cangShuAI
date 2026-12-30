package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysOperLog;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 操作日志业务接口。
 */
public interface ISysOperLogService {

    boolean insertOperLog(SysOperLog operLog);

    Page<SysOperLog> selectOperLogPage(SysOperLog operLog, PageQuery pageQuery);

    /** 全量查询（导出用） */
    List<SysOperLog> selectOperLogList(SysOperLog operLog);

    SysOperLog selectOperLogById(Long operId);

    boolean deleteOperLogByIds(Long[] operIds);

    void cleanOperLog();
}