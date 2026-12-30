package com.cangshu.framework.security;

import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import tools.jackson.databind.JsonNode;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 轻量 JWT（HS256）实现：仅依赖 JDK 密码学 API 与 Jackson 3，无第三方 JWT 库。
 * 恒定时间比较签名，防时序攻击。
 */
public final class JwtUtils {

    private static final String HEADER_JSON = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();
    private static final Pattern JWT_PART_SEPARATOR = Pattern.compile("\\.");

    private JwtUtils() {
    }

    /** 生成令牌：claims 建议包含 login_user_key / sub（有效期由 Redis 会话 TTL 控制，令牌本身不含 exp） */
    public static String create(String secret, Map<String, Object> claims) {
        String headerPart = base64Url(HEADER_JSON.getBytes(StandardCharsets.UTF_8));
        String payloadPart = base64Url(JsonUtils.toJsonString(claims).getBytes(StandardCharsets.UTF_8));
        String signingInput = headerPart + "." + payloadPart;
        return signingInput + "." + sign(signingInput, secret);
    }

    /** 校验签名并解析载荷；签名不合法 / 格式错误返回 null */
    public static JsonNode parse(String token, String secret) {
        if (StringUtils.isBlank(token) || StringUtils.isBlank(secret)) {
            return null;
        }
        String[] parts = JWT_PART_SEPARATOR.split(token);
        if (parts.length != 3) {
            return null;
        }
        String signingInput = parts[0] + "." + parts[1];
        String expected = sign(signingInput, secret);
        if (!MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8))) {
            return null;
        }
        try {
            return JsonUtils.getMapper().readTree(URL_DECODER.decode(parts[1]));
        } catch (Exception e) {
            return null;
        }
    }

    private static String sign(String data, String secret) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_ALGORITHM));
            return base64Url(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("JWT 签名失败", e);
        }
    }

    private static String base64Url(byte[] data) {
        return URL_ENCODER.encodeToString(data);
    }
}