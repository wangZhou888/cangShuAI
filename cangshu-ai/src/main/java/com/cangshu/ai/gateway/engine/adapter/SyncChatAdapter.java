package com.cangshu.ai.gateway.engine.adapter;

import com.cangshu.ai.gateway.engine.EngineChatCommand;
import com.cangshu.ai.gateway.engine.EngineChatResult;

/**
 * 同步调用适配器 SPI：框架无关的一次性对话调用。
 * 每个「引擎 x 调用模式」（同步/流式）各自一个实现，
 * 引擎（ChatEngine）只做能力分派，客户端构建与缓存下沉到适配器。
 */
public interface SyncChatAdapter {

    EngineChatResult chat(EngineChatCommand command);
}
