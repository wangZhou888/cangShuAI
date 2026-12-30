package com.cangshu.ai.gateway.memory;

import java.util.List;

/**
 * 工作记忆的中立消息载体（Redis 存储格式）。
 * 不直接序列化引擎消息对象（多态类型反序列化脆弱），
 * 以 role+content+图片地址 的扁平结构存取，加载时再按角色重建 LangChain4j 消息。
 * <p>
 * 图片只存上传地址、不存 base64：同一份 Redis 缓存会被反复读，几十 MB 的 base64 放这儿会把
 * 缓存当图床用；真正的字节在重建消息时按地址读盘转出来（文件已清理则这张图静默跳过）。
 *
 * @param role    消息角色码（system/user/assistant/tool，见 ChatRole）
 * @param content 消息文本
 * @param images  图片地址列表（仅 user 消息可能非空，可为 null）
 */
public record ChatMessageRecord(String role, String content, List<String> images) {
}
