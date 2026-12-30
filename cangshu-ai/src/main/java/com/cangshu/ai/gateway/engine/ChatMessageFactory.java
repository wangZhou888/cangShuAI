package com.cangshu.ai.gateway.engine;

import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.Content;
import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;

import java.util.ArrayList;
import java.util.List;

/**
 * 网关消息构造：直接使用 LangChain4j 消息体系作为网关内部规范模型。
 * 完整待发送列表 = 本轮 system（可选）+ 会话历史窗口 + 本轮 user（文字 + 可选图片）。
 */
public final class ChatMessageFactory {

    private ChatMessageFactory() {
    }

    /**
     * 组装引擎待发送的完整消息列表。
     *
     * @param systemPrompt 本轮系统提示词（可为空）
     * @param history      会话记忆窗口内的历史消息（可为空）
     * @param prompt       本轮用户提问
     * @param images       本轮图片（已由网关读盘转好，可为空）
     */
    public static List<ChatMessage> build(String systemPrompt, List<ChatMessage> history, String prompt,
                                          List<ImageContent> images) {
        List<ChatMessage> messages = new ArrayList<>();
        if (StringUtils.isNotBlank(systemPrompt)) {
            messages.add(SystemMessage.from(systemPrompt));
        }
        if (history != null && !history.isEmpty()) {
            messages.addAll(history);
        }
        messages.add(userMessage(prompt, images));
        return messages;
    }

    /**
     * 用户消息构造：无图时保持纯文本形态（多数请求如此，消息体不带多余的 content 数组）；
     * 有图时文字在前、图片在后，与多模态接口的常规排布一致。
     */
    public static UserMessage userMessage(String prompt, List<ImageContent> images) {
        String text = prompt == null ? "" : prompt;
        if (images == null || images.isEmpty()) {
            return UserMessage.from(text);
        }
        List<Content> contents = new ArrayList<>(images.size() + 1);
        contents.add(TextContent.from(text));
        contents.addAll(images);
        return UserMessage.from(contents);
    }
}
