package com.cangshu.ai.service.impl;

import com.cangshu.ai.domain.AiConversation;
import com.cangshu.ai.gateway.memory.ChatMemoryService;
import com.cangshu.ai.mapper.AiConversationMapper;
import com.cangshu.ai.mapper.AiMessageMapper;
import com.cangshu.common.utils.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiConversationServiceImplTest {

    @Test
    void deletesOnlyConversationsVisibleToCurrentUser() {
        AiConversationServiceImpl service = new AiConversationServiceImpl();
        AiConversationMapper conversations = mock(AiConversationMapper.class);
        AiMessageMapper messages = mock(AiMessageMapper.class);
        ChatMemoryService memory = mock(ChatMemoryService.class);
        ReflectionTestUtils.setField(service, "aiConversationMapper", conversations);
        ReflectionTestUtils.setField(service, "aiMessageMapper", messages);
        ReflectionTestUtils.setField(service, "chatMemoryService", memory);

        AiConversation visible = new AiConversation();
        visible.setId(1L);
        visible.setUserId(7L);
        visible.setConversationId("conversation-1");
        when(conversations.selectListByQuery(any())).thenReturn(List.of(visible));

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            service.deleteAiConversationByIds(new Long[]{1L, 2L});
        }

        verify(conversations).deleteBatchByIds(List.of(1L));
        verify(messages).deleteByQuery(any());
        verify(memory).evict(7L, "conversation-1");
    }
}
