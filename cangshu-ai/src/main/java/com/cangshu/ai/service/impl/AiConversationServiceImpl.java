package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiConversation;
import com.cangshu.ai.domain.AiMessage;
import com.cangshu.ai.domain.AiModel;
import com.cangshu.ai.domain.table.AiConversationTableDef;
import com.cangshu.ai.domain.table.AiMessageTableDef;
import com.cangshu.ai.enums.AiConversationColumn;
import com.cangshu.ai.gateway.memory.ChatMemoryService;
import com.cangshu.ai.mapper.AiConversationMapper;
import com.cangshu.ai.mapper.AiMessageMapper;
import com.cangshu.ai.mapper.AiModelMapper;
import com.cangshu.ai.service.AiConversationService;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * AI会话历史业务实现。
 * 数据隔离：普通用户的查询/删除均强制限定当前登录用户（与密钥/日志模块同一约定），管理员可见并代管全部会话；
 * 消息按所属会话的归属人取数，保证管理员打开他人会话时读到的是该会话的真实消息。
 * 删除会话连带逻辑删除其全部消息，并同步清除 Redis 工作记忆，
 * 防止已删会话的历史经记忆重建回流到后续对话。
 */
@Service
public class AiConversationServiceImpl implements AiConversationService {

    @Autowired
    private AiConversationMapper aiConversationMapper;
    @Autowired
    private AiMessageMapper aiMessageMapper;
    @Autowired
    private ChatMemoryService chatMemoryService;
    @Autowired
    private AiModelMapper aiModelMapper;

    @Override
    public Page<AiConversation> selectAiConversationPage(AiConversation entity, PageQuery pageQuery) {
        AiConversationTableDef table = AiConversationTableDef.AI_CONVERSATION;
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_ID.eq(currentUserId()).when(selfOnly()))
                .and(table.TITLE.like(entity.getTitle()).when(StringUtils.isNotBlank(entity.getTitle())))
                .and(table.MODEL_ID.eq(entity.getModelId()).when(entity.getModelId() != null));
        QueryUtils.applyOrderBy(query, pageQuery, AiConversationColumn.class,
                AiConversationColumn.LAST_TIME, false);
        Page<AiConversation> page = aiConversationMapper.paginate(pageQuery.page(), query);
        fillModelName(page.getRecords());
        return page;
    }

    @Override
    public List<AiMessage> selectMessagesByConversationId(String conversationId) {
        if (StringUtils.isBlank(conversationId)) {
            throw new ServiceException("会话ID不能为空");
        }
        // 先校验会话可见性（查不到即越权或不存在），再按时间正序取该会话归属人的消息
        AiConversation conversation = findVisibleConversation(conversationId);
        AiMessageTableDef table = AiMessageTableDef.AI_MESSAGE;
        return aiMessageMapper.selectListByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(conversation.getUserId()))
                .and(table.CONVERSATION_ID.eq(conversationId))
                .orderBy(table.ID, true));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAiConversationByIds(Long[] ids) {
        AiConversationTableDef table = AiConversationTableDef.AI_CONVERSATION;
        // 普通用户仅限删除本人会话，管理员可删除任意会话
        List<AiConversation> conversations = aiConversationMapper.selectListByQuery(QueryWrapper.create()
                .where(table.ID.in(Arrays.asList(ids)))
                .and(table.USER_ID.eq(currentUserId()).when(selfOnly())));
        if (conversations.isEmpty()) {
            throw new ServiceException("会话不存在或无权操作");
        }
        AiMessageTableDef msgTable = AiMessageTableDef.AI_MESSAGE;
        for (AiConversation conversation : conversations) {
            // 消息逻辑删除（del_flag=2），会话经 @Column(isLogicDelete) 同样逻辑删除
            aiMessageMapper.deleteByQuery(QueryWrapper.create()
                    .where(msgTable.USER_ID.eq(conversation.getUserId()))
                    .and(msgTable.CONVERSATION_ID.eq(conversation.getConversationId())));
            chatMemoryService.evict(conversation.getUserId(), conversation.getConversationId());
        }
        List<Long> visibleIds = conversations.stream().map(AiConversation::getId).toList();
        aiConversationMapper.deleteBatchByIds(visibleIds);
        return true;
    }

    private AiConversation findVisibleConversation(String conversationId) {
        AiConversationTableDef table = AiConversationTableDef.AI_CONVERSATION;
        AiConversation conversation = aiConversationMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.CONVERSATION_ID.eq(conversationId))
                .and(table.USER_ID.eq(currentUserId()).when(selfOnly())));
        if (conversation == null) {
            throw new ServiceException("会话不存在或无权操作");
        }
        return conversation;
    }

    private Long currentUserId() {
        return SecurityUtils.getUserId();
    }

    /** 是否只允许访问本人数据：管理员可访问全部 */
    private boolean selfOnly() {
        return !SecurityUtils.isAdmin();
    }

    /** 批量回填模型名称（列表展示用，不依赖前端下拉数据源是否含停用模型） */
    private void fillModelName(List<AiConversation> conversations) {
        if (conversations == null || conversations.isEmpty()) {
            return;
        }
        Set<Long> modelIds = conversations.stream()
                .map(AiConversation::getModelId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (modelIds.isEmpty()) {
            return;
        }
        Map<Long, String> nameMap = aiModelMapper.selectListByIds(modelIds).stream()
                .collect(Collectors.toMap(AiModel::getId, AiModel::getModelName, (a, b) -> a));
        conversations.forEach(item -> item.setModelName(nameMap.get(item.getModelId())));
    }
}
