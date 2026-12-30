package com.cangshu.common.utils;

import java.nio.ByteBuffer;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;

/**
 * ID 工具。
 */
public class IdUtils {

    private static final Pattern UUID_FORMAT = Pattern.compile("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})");

    /** 32 位无横线 UUID */
    @SuppressWarnings("PMD.LowerCamelCaseVariableNamingRule")
    public static String randomUUID() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 22 位短 UUID（URL 安全，适合做 token 标识） */
    @SuppressWarnings("PMD.LowerCamelCaseVariableNamingRule")
    public static String simpleUUID() {
        UUID uuid = UUID.randomUUID();
        byte[] bytes = ByteBuffer.allocate(16)
                .putLong(uuid.getMostSignificantBits())
                .putLong(uuid.getLeastSignificantBits())
                .array();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** 16 位短 ID（日志链路等低冲突场景） */
    @SuppressWarnings("PMD.LowerCamelCaseVariableNamingRule")
    public static String shortUUID() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(ByteBuffer.allocate(12)
                        .putLong(System.nanoTime())
                        .putInt(ThreadLocalRandom.current().nextInt(Integer.MAX_VALUE))
                        .array());
    }

    /** 还原 32 位无横线 UUID 为标准格式 */
    @SuppressWarnings("PMD.LowerCamelCaseVariableNamingRule")
    public static String toUUID(String hex32) {
        if (StringUtils.isBlank(hex32) || hex32.length() != 32) {
            return hex32;
        }
        return UUID_FORMAT.matcher(hex32).replaceFirst("$1-$2-$3-$4-$5");
    }
}