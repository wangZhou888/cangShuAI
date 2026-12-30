package com.cangshu.ai.service;

import com.cangshu.ai.domain.AiModel;
import com.cangshu.common.core.domain.PageQuery;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * AI模型信息业务接口
 */
public interface AiModelService {

    Page<AiModel> selectAiModelPage(AiModel entity, PageQuery pageQuery);

    List<AiModel> selectAiModelList(AiModel entity);

    /** 下拉选项：仅启用状态的模型，可按厂商/类型收窄，供其它业务页面选择 */
    List<AiModel> selectAiModelOptions(Long vendorId, String modelType);

    AiModel selectAiModelById(Long id);

    boolean insertAiModel(AiModel entity);

    boolean updateAiModel(AiModel entity);

    boolean deleteAiModelByIds(Long[] ids);

    boolean checkModelCodeUnique(AiModel entity);
}
