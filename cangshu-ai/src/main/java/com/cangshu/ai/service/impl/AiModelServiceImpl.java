package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiModel;
import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.domain.table.AiModelTableDef;
import com.cangshu.ai.enums.AiStatus;
import com.cangshu.ai.mapper.AiModelMapper;
import com.cangshu.ai.mapper.AiVendorMapper;
import com.cangshu.ai.service.AiModelService;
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
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * AI模型信息业务实现。
 */
@Service
public class AiModelServiceImpl implements AiModelService {

    @Autowired
    private AiModelMapper aiModelMapper;

    @Autowired
    private AiVendorMapper aiVendorMapper;

    @Override
    public Page<AiModel> selectAiModelPage(AiModel entity, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(entity);
        QueryUtils.applyOrderBy(query, pageQuery, AiModelTableDef.AI_MODEL.ID, false);
        Page<AiModel> page = aiModelMapper.paginate(pageQuery.page(), query);
        fillVendorName(page.getRecords());
        return page;
    }

    @Override
    public List<AiModel> selectAiModelList(AiModel entity) {
        List<AiModel> list = aiModelMapper.selectListByQuery(
                buildQuery(entity).orderBy(AiModelTableDef.AI_MODEL.ID, false));
        fillVendorName(list);
        return list;
    }

    @Override
    public List<AiModel> selectAiModelOptions(Long vendorId, String modelType) {
        AiModelTableDef table = AiModelTableDef.AI_MODEL;
        List<AiModel> list = aiModelMapper.selectListByQuery(QueryWrapper.create()
                .where(table.STATUS.eq(AiStatus.ENABLED.getCode()))
                .and(table.VENDOR_ID.eq(vendorId).when(vendorId != null))
                .and(table.MODEL_TYPE.eq(modelType).when(StringUtils.isNotBlank(modelType)))
                .orderBy(table.ID, true));
        fillVendorName(list);
        return list;
    }

    @Override
    public AiModel selectAiModelById(Long id) {
        AiModel model = aiModelMapper.selectOneById(id);
        if (model != null && model.getVendorId() != null) {
            AiVendor vendor = aiVendorMapper.selectOneById(model.getVendorId());
            model.setVendorName(vendor != null ? vendor.getVendorName() : null);
        }
        return model;
    }

    @Override
    public boolean insertAiModel(AiModel entity) {
        if (!checkModelCodeUnique(entity)) {
            throw new ServiceException("新增模型'" + entity.getModelName() + "'失败，该厂商下模型编码已存在");
        }
        AuditUtils.fillCreate(entity);
        return aiModelMapper.insertSelective(entity) > 0;
    }

    @Override
    public boolean updateAiModel(AiModel entity) {
        if (!checkModelCodeUnique(entity)) {
            throw new ServiceException("修改模型'" + entity.getModelName() + "'失败，该厂商下模型编码已存在");
        }
        AuditUtils.fillUpdate(entity);
        return aiModelMapper.update(entity, true) > 0;
    }

    @Override
    public boolean deleteAiModelByIds(Long[] ids) {
        aiModelMapper.deleteBatchByIds(Arrays.asList(ids));
        return true;
    }

    @Override
    public boolean checkModelCodeUnique(AiModel entity) {
        AiModelTableDef table = AiModelTableDef.AI_MODEL;
        QueryWrapper query = QueryWrapper.create()
                .where(table.VENDOR_ID.eq(entity.getVendorId()))
                .and(table.MODEL_CODE.eq(entity.getModelCode()));
        if (entity.getId() != null) {
            query.and(table.ID.ne(entity.getId()));
        }
        return aiModelMapper.selectCountByQuery(query) == 0;
    }

    /** 批量回填厂商名称（展示用） */
    private void fillVendorName(List<AiModel> models) {
        if (models == null || models.isEmpty()) {
            return;
        }
        Set<Long> vendorIds = models.stream()
                .map(AiModel::getVendorId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (vendorIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = aiVendorMapper.selectListByIds(vendorIds).stream()
                .collect(Collectors.toMap(AiVendor::getId, AiVendor::getVendorName, (a, b) -> a));
        models.forEach(model -> model.setVendorName(nameMap.get(model.getVendorId())));
    }

    private QueryWrapper buildQuery(AiModel entity) {
        AiModelTableDef table = AiModelTableDef.AI_MODEL;
        QueryWrapper query = QueryWrapper.create()
                .where(table.VENDOR_ID.eq(entity.getVendorId()).when(entity.getVendorId() != null))
                .and(table.MODEL_NAME.like(entity.getModelName()).when(StringUtils.isNotBlank(entity.getModelName())))
                .and(table.MODEL_CODE.like(entity.getModelCode()).when(StringUtils.isNotBlank(entity.getModelCode())))
                .and(table.MODEL_TYPE.eq(entity.getModelType()).when(StringUtils.isNotBlank(entity.getModelType())))
                .and(table.STATUS.eq(entity.getStatus()).when(StringUtils.isNotBlank(entity.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, entity.getParams());
        return query;
    }
}
