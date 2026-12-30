package com.cangshu.ai.service;

import com.cangshu.ai.domain.AiCallLog;
import com.cangshu.common.core.domain.PageQuery;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * AI接口调用日志业务接口
 */
public interface AiCallLogService {

    Page<AiCallLog> selectAiCallLogPage(AiCallLog entity, PageQuery pageQuery);

    List<AiCallLog> selectAiCallLogList(AiCallLog entity);

    AiCallLog selectAiCallLogById(Long id);

    boolean insertAiCallLog(AiCallLog entity);

    boolean updateAiCallLog(AiCallLog entity);

    boolean deleteAiCallLogByIds(Long[] ids);

    boolean cleanAiCallLog();
}
