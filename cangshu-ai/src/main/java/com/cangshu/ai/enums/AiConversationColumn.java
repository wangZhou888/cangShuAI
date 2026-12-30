package com.cangshu.ai.enums;

import com.cangshu.ai.domain.table.AiConversationTableDef;
import com.cangshu.common.core.domain.TableColumn;
import com.mybatisflex.core.query.QueryColumn;

/**
 * ai_conversation 表列枚举：列名唯一可信来源（用法同 AiApiKeyColumn）。
 */
public enum AiConversationColumn implements TableColumn {

    /** 主键 */
    ID(AiConversationTableDef.AI_CONVERSATION.ID),
    /** 所属用户 */
    USER_ID(AiConversationTableDef.AI_CONVERSATION.USER_ID),
    /** 会话标识 */
    CONVERSATION_ID(AiConversationTableDef.AI_CONVERSATION.CONVERSATION_ID),
    /** 会话标题 */
    TITLE(AiConversationTableDef.AI_CONVERSATION.TITLE),
    /** 模型 */
    MODEL_ID(AiConversationTableDef.AI_CONVERSATION.MODEL_ID),
    /** 最后活跃时间 */
    LAST_TIME(AiConversationTableDef.AI_CONVERSATION.LAST_TIME),
    /** 删除标记 */
    DEL_FLAG(AiConversationTableDef.AI_CONVERSATION.DEL_FLAG),
    /** 创建者 */
    CREATE_BY(AiConversationTableDef.AI_CONVERSATION.CREATE_BY),
    /** 创建时间 */
    CREATE_TIME(AiConversationTableDef.AI_CONVERSATION.CREATE_TIME),
    /** 更新者 */
    UPDATE_BY(AiConversationTableDef.AI_CONVERSATION.UPDATE_BY),
    /** 更新时间 */
    UPDATE_TIME(AiConversationTableDef.AI_CONVERSATION.UPDATE_TIME),
    /** 备注 */
    REMARK(AiConversationTableDef.AI_CONVERSATION.REMARK);

    private final QueryColumn ref;

    AiConversationColumn(QueryColumn ref) {
        this.ref = ref;
    }

    @Override
    public QueryColumn ref() {
        return ref;
    }
}
