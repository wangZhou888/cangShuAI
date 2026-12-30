package com.cangshu.ai.gateway.memory;

import com.cangshu.ai.domain.AiConversation;
import com.cangshu.ai.domain.AiMessage;
import com.cangshu.ai.domain.table.AiConversationTableDef;
import com.cangshu.ai.domain.table.AiMessageTableDef;
import com.cangshu.ai.enums.ChatRole;
import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.engine.ChatMessageFactory;
import com.cangshu.ai.gateway.vision.VisionImageService;
import com.cangshu.ai.mapper.AiConversationMapper;
import com.cangshu.ai.mapper.AiMessageMapper;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 会话工作记忆服务（多轮对话上下文）。
 * 双存储架构：DB（ai_conversation/ai_message）为全量历史与重建来源，
 * Redis 仅缓存滑动窗口内的最近 N 条（TTL 过期，miss 时自动从 DB 重建）。
 * 消息以 LangChain4j ChatMessage 体系进出，与引擎层共用同一份会话历史。
 * Redis 故障静默降级为直读 DB，不阻断对话。
 */
@Slf4j
@Component
public class ChatMemoryService {

    /** Redis 工作记忆 key 前缀（按用户+会话隔离） */
    private static final String MEMORY_KEY_PREFIX = "ai_chat_memory:";
    /** 会话标题取首条提问的最大长度 */
    private static final int TITLE_MAX_LENGTH = 100;

    @Autowired
    private RedisCache redisCache;
    @Autowired
    private AiMessageMapper aiMessageMapper;
    @Autowired
    private AiConversationMapper aiConversationMapper;
    @Autowired
    private AiGatewayProperties gatewayProperties;
    @Autowired
    private VisionImageService visionImageService;

    /** 会话最近一轮的用量元数据（落库/展示用） */
    public record TurnMeta(Long userId, String conversationId, Long modelId, String engine,
                           String requestId, Integer promptTokens, Integer completionTokens,
                           Integer totalTokens) {
    }

    /**
     * 加载会话窗口内历史消息（不含本轮 system/user 输入）。
     * 记忆未启用返回空列表。
     */
    public List<ChatMessage> loadHistory(Long userId, String conversationId) {
        AiGatewayProperties.Memory memory = gatewayProperties.getMemory();
        if (!memory.isEnabled() || StringUtils.isBlank(conversationId)) {
            return List.of();
        }
        List<ChatMessageRecord> records = loadRecords(userId, conversationId, memory);
        List<ChatMessage> history = new ArrayList<>(records.size());
        for (ChatMessageRecord record : records) {
            ChatMessage message = toMessage(record);
            if (message != null) {
                history.add(message);
            }
        }
        return history;
    }

    /**
     * 流式对话开始即预建会话记录（只建会话、不写消息）：慢模型生成期间让会话在列表里可见、可回切。
     * 失败仅留痕不阻断对话；一轮真正落库仍走 {@link #appendTurn}（会话同为 upsert 语义，重复调用幂等）。
     */
    public void ensureConversation(TurnMeta meta, String userContent) {
        AiGatewayProperties.Memory memory = gatewayProperties.getMemory();
        if (!memory.isEnabled() || StringUtils.isBlank(meta.conversationId())) {
            return;
        }
        try {
            upsertConversation(meta, userContent);
        } catch (RuntimeException e) {
            log.error("[AI记忆] 会话预建失败 userId={}, conversationId={}, requestId={}",
                    meta.userId(), meta.conversationId(), meta.requestId(), e);
        }
    }

    /**
     * 追加一轮对话记忆：DB 落库（user+assistant 两条 + 会话 upsert）为权威，
     * Redis 窗口同步刷新；未产出有效内容的失败不要调本方法（半截失败不入历史）。
     * 用户主动点「停止」时由网关以已产出的部分正文调用（token 为空），保证已输出内容可回看；
     * 关浏览器/断网不取消生成，服务端会继续跑完并以完整一轮调用本方法。
     *
     * @param userImages 本轮用户提交的图片地址（可为空，落 ai_message.images 供历史回放重建图片）
     * @param reasoning  本轮助手思考过程（可为空，仅落库供回看，不进 Redis 窗口也不回灌模型）
     */
    public void appendTurn(TurnMeta meta, String userContent, List<String> userImages,
                           String assistantContent, String reasoning) {
        AiGatewayProperties.Memory memory = gatewayProperties.getMemory();
        if (!memory.isEnabled() || StringUtils.isBlank(meta.conversationId())) {
            return;
        }
        try {
            upsertConversation(meta, userContent);
            insertMessage(meta, ChatRole.USER, userContent, toImagesJson(userImages), null, null, null, null);
            insertMessage(meta, ChatRole.ASSISTANT, assistantContent, null,
                    meta.promptTokens(), meta.completionTokens(), meta.totalTokens(), reasoning);
        } catch (RuntimeException e) {
            // 历史落库失败不阻断对话返回，但必须留痕（记忆缺失由下一轮体现）
            log.error("[AI记忆] 会话落库失败 userId={}, conversationId={}, requestId={}",
                    meta.userId(), meta.conversationId(), meta.requestId(), e);
            return;
        }
        refreshCache(meta.userId(), meta.conversationId(), memory);
    }

    /** 删除会话时同步清除 Redis 工作记忆 */
    public void evict(Long userId, String conversationId) {
        try {
            redisCache.deleteObject(memoryKey(userId, conversationId));
        } catch (RuntimeException e) {
            log.warn("[AI记忆] 清除Redis记忆失败 conversationId={}, error={}", conversationId, e.getMessage());
        }
    }

    private List<ChatMessageRecord> loadRecords(Long userId, String conversationId,
                                                AiGatewayProperties.Memory memory) {
        String key = memoryKey(userId, conversationId);
        try {
            String json = redisCache.getCacheObject(key);
            if (StringUtils.isNotBlank(json)) {
                List<ChatMessageRecord> cached = JsonUtils.parseArray(json, ChatMessageRecord.class);
                if (cached != null) {
                    return cached;
                }
            }
        } catch (RuntimeException e) {
            log.warn("[AI记忆] 读取Redis失败，降级直读DB conversationId={}, error={}", conversationId, e.getMessage());
        }
        // miss/Redis 异常：从 DB 重建最近窗口并回写缓存
        List<ChatMessageRecord> rebuilt = reconstructFromDb(userId, conversationId, memory.getWindowSize());
        writeCache(userId, conversationId, rebuilt, memory);
        return rebuilt;
    }

    /**
     * 从 ai_message 取该会话最近 windowSize 条 user/assistant 消息（正序）。
     * 只读 content/images 不读 reasoning：思考过程回灌给模型既白烧 token，也会被多数厂商判 400，
     * 因此它只落库供前端回看，工作记忆里不带它。
     */
    private List<ChatMessageRecord> reconstructFromDb(Long userId, String conversationId, int windowSize) {
        AiMessageTableDef table = AiMessageTableDef.AI_MESSAGE;
        List<AiMessage> rows = aiMessageMapper.selectListByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(userId))
                .and(table.CONVERSATION_ID.eq(conversationId))
                .and(table.MSG_ROLE.in(ChatRole.USER.getCode(), ChatRole.ASSISTANT.getCode()))
                .orderBy(table.ID, false)
                .limit(windowSize));
        Collections.reverse(rows);
        List<ChatMessageRecord> records = new ArrayList<>(rows.size());
        for (AiMessage row : rows) {
            records.add(new ChatMessageRecord(row.getMsgRole(), row.getContent(), parseImages(row.getImages())));
        }
        return records;
    }

    /** DB 落库后以 DB 最新窗口为准回写 Redis（天然完成滑动窗口裁剪） */
    private void refreshCache(Long userId, String conversationId, AiGatewayProperties.Memory memory) {
        try {
            List<ChatMessageRecord> latest = reconstructFromDb(userId, conversationId, memory.getWindowSize());
            writeCache(userId, conversationId, latest, memory);
        } catch (RuntimeException e) {
            log.warn("[AI记忆] 刷新Redis窗口失败 conversationId={}, error={}", conversationId, e.getMessage());
        }
    }

    private void writeCache(Long userId, String conversationId, List<ChatMessageRecord> records,
                            AiGatewayProperties.Memory memory) {
        try {
            redisCache.setCacheObject(memoryKey(userId, conversationId), JsonUtils.toJsonString(records),
                    Duration.ofMinutes(memory.getTtlMinutes()));
        } catch (RuntimeException e) {
            log.warn("[AI记忆] 写入Redis失败（DB已落库不影响正确性）conversationId={}, error={}",
                    conversationId, e.getMessage());
        }
    }

    /** 会话 upsert：首轮建记录并以本次提问生成标题；存量会话仅刷新活跃时间/模型，标题不覆盖 */
    private void upsertConversation(TurnMeta meta, String userContent) {
        AiConversationTableDef table = AiConversationTableDef.AI_CONVERSATION;
        AiConversation conversation = aiConversationMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(meta.userId()))
                .and(table.CONVERSATION_ID.eq(meta.conversationId())));
        if (conversation == null) {
            conversation = new AiConversation();
            conversation.setUserId(meta.userId());
            conversation.setConversationId(meta.conversationId());
            conversation.setTitle(StringUtils.substring(nullToEmpty(userContent), 0, TITLE_MAX_LENGTH));
            conversation.setModelId(meta.modelId());
            conversation.setLastTime(LocalDateTime.now());
            AuditUtils.fillCreate(conversation);
            aiConversationMapper.insert(conversation);
        } else {
            conversation.setModelId(meta.modelId());
            conversation.setLastTime(LocalDateTime.now());
            if (StringUtils.isBlank(conversation.getTitle())) {
                conversation.setTitle(StringUtils.substring(nullToEmpty(userContent), 0, TITLE_MAX_LENGTH));
            }
            AuditUtils.fillUpdate(conversation);
            aiConversationMapper.update(conversation, true);
        }
    }

    private void insertMessage(TurnMeta meta, ChatRole role, String content, String images,
                               Integer promptTokens, Integer completionTokens, Integer totalTokens,
                               String reasoning) {
        AiMessage message = new AiMessage();
        message.setUserId(meta.userId());
        message.setConversationId(meta.conversationId());
        message.setMsgRole(role.getCode());
        message.setContent(content);
        message.setReasoning(reasoning);
        message.setImages(images);
        message.setModelId(meta.modelId());
        message.setEngine(meta.engine());
        message.setRequestId(meta.requestId());
        message.setPromptTokens(promptTokens);
        message.setCompletionTokens(completionTokens);
        message.setTotalTokens(totalTokens);
        AuditUtils.fillCreate(message);
        aiMessageMapper.insert(message);
    }

    /** 历史消息重建：tool 消息不回放（落库只保留 user/assistant 正文），跳过 */
    private ChatMessage toMessage(ChatMessageRecord record) {
        return ChatRole.of(record.role()).map(role -> switch (role) {
            case SYSTEM -> (ChatMessage) SystemMessage.from(nullToEmpty(record.content()));
            case USER -> userMessage(record);
            // 仅思考无正文的停止回复（只输出了思考就被用户停止）不是有效回复，跳过不回灌模型
            case ASSISTANT -> StringUtils.isBlank(record.content()) ? null
                    : dev.langchain4j.data.message.AiMessage.from(record.content());
            case TOOL -> null;
        }).orElse(null);
    }

    /**
     * 历史用户消息：图片按地址读本地文件转出。
     * 读不到（文件被清理、地址来自旧环境）只丢那一张图并记日志，
     * 否则一条过期图片就能让整个会话再也问不动——用户看到的是「答不了」，不是「图没了」。
     */
    private UserMessage userMessage(ChatMessageRecord record) {
        List<ImageContent> images = visionImageService.readForHistory(record.images());
        return ChatMessageFactory.userMessage(nullToEmpty(record.content()), images);
    }

    /** ai_message.images 的 JSON 数组串 → 地址列表（空值与坏数据一律按无图处理） */
    private List<String> parseImages(String imagesJson) {
        if (StringUtils.isBlank(imagesJson)) {
            return List.of();
        }
        try {
            List<String> urls = JsonUtils.parseArray(imagesJson, String.class);
            return urls == null ? List.of() : urls;
        } catch (RuntimeException e) {
            log.warn("[AI记忆] 图片地址解析失败，按无图处理 json={}", StringUtils.substring(imagesJson, 0, 200));
            return List.of();
        }
    }

    /** 地址列表 → 落库 JSON（无图写 null，避免每行都存一个空数组） */
    private String toImagesJson(List<String> images) {
        if (images == null || images.isEmpty()) {
            return null;
        }
        return JsonUtils.toJsonString(images);
    }

    private String memoryKey(Long userId, String conversationId) {
        return MEMORY_KEY_PREFIX + userId + ":" + conversationId;
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
