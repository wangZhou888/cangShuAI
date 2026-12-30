package com.cangshu.ai.gateway.engine;

import com.cangshu.ai.gateway.tool.AgentTool;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * 模型客户端缓存指纹：仅哈希影响连接与生成行为的字段
 * （地址/密钥/模型/温度/maxTokens + 工具名与schema），不含提示词与登录人上下文，
 * 同一密钥+模型+参数+工具组合的不同请求复用同一个客户端实例。
 */
public final class ClientCacheKeys {

    private ClientCacheKeys() {
    }

    public static String of(EngineChatCommand command) {
        StringBuilder raw = new StringBuilder(String.join("\u0001",
                command.baseUrl(), command.apiKey(), command.modelCode(),
                String.valueOf(command.temperature()), String.valueOf(command.maxTokens())));
        if (command.hasTools()) {
            for (AgentTool tool : command.tools()) {
                raw.append("\u0002").append(tool.name()).append('=').append(tool.toJsonSchema());
            }
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
