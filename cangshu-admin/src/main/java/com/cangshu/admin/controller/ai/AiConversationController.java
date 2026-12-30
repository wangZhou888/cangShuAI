package com.cangshu.admin.controller.ai;

import com.cangshu.ai.domain.AiConversation;
import com.cangshu.ai.domain.AiMessage;
import com.cangshu.ai.service.AiConversationService;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI会话历史Controller（网关多轮对话的会话与消息回看/删除）
 */
@Tag(name = "AI会话记录", description = "AI网关会话历史查询与删除")
@RestController
@RequestMapping("/ai/conversation")
public class AiConversationController extends BaseController {

    @Autowired
    private AiConversationService aiConversationService;

    @PreAuthorize("@ss.hasPermi('ai:conversation:list')")
    @Operation(summary = "分页查询我的会话列表")
    @GetMapping("/list")
    public R<TableData<AiConversation>> list(AiConversation entity) {
        return R.ok(toTable(aiConversationService.selectAiConversationPage(entity, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('ai:conversation:query')")
    @Operation(summary = "查询会话消息（按时间正序）")
    @GetMapping("/{conversationId}/messages")
    public R<List<AiMessage>> messages(@Parameter(description = "会话ID") @PathVariable String conversationId) {
        return R.ok(aiConversationService.selectMessagesByConversationId(conversationId));
    }

    @PreAuthorize("@ss.hasPermi('ai:conversation:remove')")
    @Operation(summary = "批量删除会话（连带消息与Redis工作记忆）")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@Parameter(description = "会话主键ID数组") @PathVariable Long[] ids) {
        return R.by(aiConversationService.deleteAiConversationByIds(ids));
    }
}
