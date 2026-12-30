package com.cangshu.ai.service;

import com.cangshu.ai.domain.AiVendor;
import com.cangshu.common.core.domain.PageQuery;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * AI大模型厂商业务接口
 */
public interface AiVendorService {

    Page<AiVendor> selectAiVendorPage(AiVendor entity, PageQuery pageQuery);

    List<AiVendor> selectAiVendorList(AiVendor entity);

    /** 下拉选项：仅启用状态的厂商，供其它业务页面选择，不含管理页的查询条件 */
    List<AiVendor> selectAiVendorOptions();

    AiVendor selectAiVendorById(Long id);

    boolean insertAiVendor(AiVendor entity);

    boolean updateAiVendor(AiVendor entity);

    boolean deleteAiVendorByIds(Long[] ids);

    boolean checkVendorCodeUnique(AiVendor entity);
}
