package com.cangshu.common.utils;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

/**
 * JSON 工具：基于 Jackson 3（tools.jackson）。
 * Jackson 3 的读写方法抛出非受检异常，无需强制 try/catch。
 */
public class JsonUtils {

    private static final JsonMapper MAPPER = JsonMapper.builder()
            .configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .build();

    public static JsonMapper getMapper() {
        return MAPPER;
    }

    public static String toJsonString(Object value) {
        return MAPPER.writeValueAsString(value);
    }

    public static byte[] toJsonBytes(Object value) {
        return MAPPER.writeValueAsBytes(value);
    }

    public static <T> T parseObject(String json, Class<T> clazz) {
        return MAPPER.readValue(json, clazz);
    }

    public static <T> T parseObject(byte[] json, Class<T> clazz) {
        return MAPPER.readValue(json, clazz);
    }

    public static <T> List<T> parseArray(String json, Class<T> clazz) {
        return MAPPER.readValue(json, MAPPER.getTypeFactory().constructCollectionType(List.class, clazz));
    }

    public static Map<String, Object> parseMap(String json) {
        return MAPPER.readValue(json, MAPPER.getTypeFactory().constructMapType(Map.class, String.class, Object.class));
    }
}