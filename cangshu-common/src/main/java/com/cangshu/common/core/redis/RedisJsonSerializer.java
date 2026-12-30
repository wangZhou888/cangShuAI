package com.cangshu.common.core.redis;

import com.cangshu.common.utils.JsonUtils;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Redis JSON 序列化器（基于 Jackson 3）。
 * 写入 {"@class":"全限定类名","@data":...}，读取时按类型还原并提供白名单校验，防止反序列化攻击。
 */
public class RedisJsonSerializer implements RedisSerializer<Object> {

    private static final String CLASS_KEY = "@class";
    private static final String DATA_KEY = "@data";
    private static final Set<String> ALLOWED_PREFIXES = Set.of(
            "com.cangshu.", "java.lang.", "java.util.", "java.time.");

    private final JsonMapper mapper = JsonUtils.getMapper();

    /**
     * 序列化缓存包装记录（JDK 25 record）。
     * 必须用 @JsonProperty 显式指定字段名，否则记录组件名（className/value）与
     * 反序列化读取的 @class/@data 不一致，导致类型信息丢失、对象被还原为 String。
     */
    private record CachedValue(
            @JsonProperty("@class") String className,
            @JsonProperty("@data") Object value) {
    }

    @Override
    public byte[] serialize(Object value) throws SerializationException {
        if (value == null) {
            return new byte[0];
        }
        if (value instanceof String str) {
            return str.getBytes(StandardCharsets.UTF_8);
        }
        if (value instanceof Number || value instanceof Boolean) {
            return value.toString().getBytes(StandardCharsets.UTF_8);
        }
        try {
            return mapper.writeValueAsBytes(new CachedValue(value.getClass().getName(), value));
        } catch (Exception e) {
            throw new SerializationException("Redis 序列化失败: " + e.getMessage(), e);
        }
    }

    @Override
    public Object deserialize(byte[] bytes) throws SerializationException {
        if (bytes == null || bytes.length == 0) {
            return null;
        }
        String json = new String(bytes, StandardCharsets.UTF_8);
        try {
            if (!json.trim().startsWith("{")) {
                return json;
            }
            JsonNode root = mapper.readTree(json);
            JsonNode classNode = root.get(CLASS_KEY);
            JsonNode dataNode = root.get(DATA_KEY);
            if (classNode == null || dataNode == null) {
                return json;
            }
            String className = classNode.asString();
            if (!isAllowed(className)) {
                throw new SerializationException("非法的反序列化类型: " + className);
            }
            Class<?> targetClass = Class.forName(className);
            return mapper.treeToValue(dataNode, targetClass);
        } catch (SerializationException e) {
            throw e;
        } catch (Exception e) {
            throw new SerializationException("Redis 反序列化失败: " + e.getMessage(), e);
        }
    }

    private boolean isAllowed(String className) {
        return ALLOWED_PREFIXES.stream().anyMatch(className::startsWith);
    }
}