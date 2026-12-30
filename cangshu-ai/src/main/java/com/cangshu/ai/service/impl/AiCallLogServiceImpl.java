package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiCallLog;
import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.domain.table.AiCallLogTableDef;
import com.cangshu.ai.mapper.AiCallLogMapper;
import com.cangshu.ai.mapper.AiVendorMapper;
import com.cangshu.ai.service.AiCallLogService;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * AI接口调用日志业务实现。
 * 数据隔离：普通用户的查询/变更均强制限定为当前登录用户（userId 取自登录线程上下文，
 * 忽略前端传值），防止接口被伪造调用时窃取他人日志；管理员可见并清理全部日志，
 * 但代管他人日志时归属保留原调用用户。
 */
@Service
public class AiCallLogServiceImpl implements AiCallLogService {

    @Autowired
    private AiCallLogMapper aiCallLogMapper;

    @Autowired
    private AiVendorMapper aiVendorMapper;

    @Override
    public Page<AiCallLog> selectAiCallLogPage(AiCallLog entity, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(entity);
        QueryUtils.applyOrderBy(query, pageQuery, AiCallLogTableDef.AI_CALL_LOG.ID, false);
        Page<AiCallLog> page = aiCallLogMapper.paginate(pageQuery.page(), query);
        fillVendorName(page.getRecords());
        return page;
    }

    @Override
    public List<AiCallLog> selectAiCallLogList(AiCallLog entity) {
        List<AiCallLog> list = aiCallLogMapper.selectListByQuery(
                buildQuery(entity).orderBy(AiCallLogTableDef.AI_CALL_LOG.ID, false));
        fillVendorName(list);
        return list;
    }

    @Override
    public AiCallLog selectAiCallLogById(Long id) {
        AiCallLog log = findVisible(id);
        fillVendorName(List.of(log));
        return log;
    }

    @Override
    public boolean insertAiCallLog(AiCallLog entity) {
        // 归属用户强制取当前登录人，忽略前端传值
        entity.setUserId(currentUserId());
        if (StringUtils.isBlank(entity.getCreateBy())) {
            try {
                entity.setCreateBy(SecurityUtils.getUsername());
            } catch (RuntimeException e) {
                entity.setCreateBy("system");
            }
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        return aiCallLogMapper.insertSelective(entity) > 0;
    }

    @Override
    public boolean updateAiCallLog(AiCallLog entity) {
        // 先校验可见性，再回填原归属人：管理员可代管他人日志，但归属不随操作人漂移
        AiCallLog owned = findVisible(entity.getId());
        entity.setUserId(owned.getUserId());
        return aiCallLogMapper.update(entity, true) > 0;
    }

    @Override
    public boolean deleteAiCallLogByIds(Long[] ids) {
        AiCallLogTableDef table = AiCallLogTableDef.AI_CALL_LOG;
        // 普通用户仅限删除本人日志，管理员可删除任意日志
        aiCallLogMapper.deleteByQuery(QueryWrapper.create()
                .where(table.ID.in(Arrays.asList(ids)))
                .and(table.USER_ID.eq(currentUserId()).when(selfOnly())));
        return true;
    }

    @Override
    public boolean cleanAiCallLog() {
        AiCallLogTableDef table = AiCallLogTableDef.AI_CALL_LOG;
        // 普通用户清空同样仅限本人，避免伪造调用洗掉全量日志；管理员清空全部
        aiCallLogMapper.deleteByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(currentUserId()).when(selfOnly())));
        return true;
    }

    /** 按 id + 可见范围查日志，查不到即越权或不存在 */
    private AiCallLog findVisible(Long id) {
        AiCallLogTableDef table = AiCallLogTableDef.AI_CALL_LOG;
        AiCallLog log = aiCallLogMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(id))
                .and(table.USER_ID.eq(currentUserId()).when(selfOnly())));
        if (log == null) {
            throw new ServiceException("日志不存在或无权操作");
        }
        return log;
    }

    /** 当前登录用户ID（来自登录线程上下文） */
    private Long currentUserId() {
        return SecurityUtils.getUserId();
    }

    /** 是否只允许访问本人数据：管理员可访问全部 */
    private boolean selfOnly() {
        return !SecurityUtils.isAdmin();
    }

    /** 批量回填厂商名称（列表展示用，不依赖前端下拉数据源是否含停用厂商） */
    private void fillVendorName(List<AiCallLog> logs) {
        if (logs == null || logs.isEmpty()) {
            return;
        }
        Set<Long> vendorIds = logs.stream()
                .map(AiCallLog::getVendorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (vendorIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = aiVendorMapper.selectListByIds(vendorIds).stream()
                .collect(Collectors.toMap(AiVendor::getId, AiVendor::getVendorName, (a, b) -> a));
        logs.forEach(item -> item.setVendorName(nameMap.get(item.getVendorId())));
    }

    private QueryWrapper buildQuery(AiCallLog entity) {
        AiCallLogTableDef table = AiCallLogTableDef.AI_CALL_LOG;
        // 普通用户强制限定本人并忽略 entity.userId；管理员可查全部
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_ID.eq(currentUserId()).when(selfOnly()))
                .and(table.API_KEY_ID.eq(entity.getApiKeyId()).when(entity.getApiKeyId() != null))
                .and(table.VENDOR_ID.eq(entity.getVendorId()).when(entity.getVendorId() != null))
                .and(table.MODEL_ID.eq(entity.getModelId()).when(entity.getModelId() != null))
                .and(table.REQUEST_ID.like(entity.getRequestId()).when(StringUtils.isNotBlank(entity.getRequestId())))
                .and(table.STATUS.eq(entity.getStatus()).when(entity.getStatus() != null));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, entity.getParams());
        return query;
    }
}
