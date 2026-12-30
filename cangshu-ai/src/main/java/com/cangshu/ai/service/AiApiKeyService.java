package com.cangshu.ai.service;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.common.core.domain.PageQuery;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 用户API Key密钥业务接口
 */
public interface AiApiKeyService {

    Page<AiApiKey> selectAiApiKeyPage(AiApiKey entity, PageQuery pageQuery);

    List<AiApiKey> selectAiApiKeyList(AiApiKey entity);

    AiApiKey selectAiApiKeyById(Long id);

    boolean insertAiApiKey(AiApiKey entity);

    boolean updateAiApiKey(AiApiKey entity);

    boolean deleteAiApiKeyByIds(Long[] ids);

    /**
     * 获取解密后的 API Key 明文（供 AI 接口调用时使用，限当前登录用户，明文绝不返回给前端）
     */
    String selectPlainKeyValue(Long id);
}
