package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.domain.table.AiVendorTableDef;
import com.cangshu.ai.enums.AiStatus;
import com.cangshu.ai.mapper.AiVendorMapper;
import com.cangshu.ai.service.AiVendorService;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * AI大模型厂商业务实现。
 */
@Service
public class AiVendorServiceImpl implements AiVendorService {

    @Autowired
    private AiVendorMapper aiVendorMapper;

    @Override
    public Page<AiVendor> selectAiVendorPage(AiVendor entity, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(entity);
        QueryUtils.applyOrderBy(query, pageQuery, AiVendorTableDef.AI_VENDOR.ID, false);
        return aiVendorMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<AiVendor> selectAiVendorList(AiVendor entity) {
        return aiVendorMapper.selectListByQuery(
                buildQuery(entity).orderBy(AiVendorTableDef.AI_VENDOR.ID, false));
    }

    @Override
    public AiVendor selectAiVendorById(Long id) {
        return aiVendorMapper.selectOneById(id);
    }

    @Override
    public List<AiVendor> selectAiVendorOptions() {
        AiVendorTableDef table = AiVendorTableDef.AI_VENDOR;
        List<AiVendor> list = aiVendorMapper.selectListByQuery(QueryWrapper.create()
                .where(table.STATUS.eq(AiStatus.ENABLED.getCode()))
                .orderBy(table.ID, true));
        // 下拉面向非管理员，接口基础地址属管理员配置项，选择时用不到，不随选项外泄
        list.forEach(vendor -> vendor.setBaseUrl(null));
        return list;
    }

    @Override
    public boolean insertAiVendor(AiVendor entity) {
        if (!checkVendorCodeUnique(entity)) {
            throw new ServiceException("新增厂商'" + entity.getVendorName() + "'失败，厂商编码已存在");
        }
        AuditUtils.fillCreate(entity);
        return aiVendorMapper.insertSelective(entity) > 0;
    }

    @Override
    public boolean updateAiVendor(AiVendor entity) {
        if (!checkVendorCodeUnique(entity)) {
            throw new ServiceException("修改厂商'" + entity.getVendorName() + "'失败，厂商编码已存在");
        }
        AuditUtils.fillUpdate(entity);
        return aiVendorMapper.update(entity, true) > 0;
    }

    @Override
    public boolean deleteAiVendorByIds(Long[] ids) {
        aiVendorMapper.deleteBatchByIds(Arrays.asList(ids));
        return true;
    }

    @Override
    public boolean checkVendorCodeUnique(AiVendor entity) {
        AiVendorTableDef table = AiVendorTableDef.AI_VENDOR;
        QueryWrapper query = QueryWrapper.create().where(table.VENDOR_CODE.eq(entity.getVendorCode()));
        if (entity.getId() != null) {
            query.and(table.ID.ne(entity.getId()));
        }
        return aiVendorMapper.selectCountByQuery(query) == 0;
    }

    private QueryWrapper buildQuery(AiVendor entity) {
        AiVendorTableDef table = AiVendorTableDef.AI_VENDOR;
        QueryWrapper query = QueryWrapper.create()
                .where(table.VENDOR_NAME.like(entity.getVendorName()).when(StringUtils.isNotBlank(entity.getVendorName())))
                .and(table.VENDOR_CODE.eq(entity.getVendorCode()).when(StringUtils.isNotBlank(entity.getVendorCode())))
                .and(table.SUPPORT_TYPE.like(entity.getSupportType()).when(StringUtils.isNotBlank(entity.getSupportType())))
                .and(table.STATUS.eq(entity.getStatus()).when(StringUtils.isNotBlank(entity.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, entity.getParams());
        return query;
    }
}
