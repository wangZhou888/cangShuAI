package com.cangshu.ai.service;

import com.cangshu.ai.domain.AiConversation;
import com.cangshu.ai.domain.AiMessage;
import com.cangshu.common.core.domain.PageQuery;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * AI会话历史业务接口（数据隔离：仅当前登录用户的会话与消息）
 */
public interface AiConversationService {

    Page<AiConversation> selectAiConversationPage(AiConversation entity, PageQuery pageQuery);

    List<AiMessage> selectMessagesByConversationId(String conversationId);

    /**
     * 按主键批量删除会话（连带删除消息与 Redis 工作记忆）
     */
    boolean deleteAiConversationByIds(Long[] ids);
}
