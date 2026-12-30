package com.cangshu.common.utils;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * API Key 对称加解密工具（双盐方案）。
 * <p>
 * 公盐（salt）：每条记录独立的 16 字节随机盐，明文形式与密文一起存库，用于 PBKDF2 派生密钥，
 * 保证同一密钥明文加密出的密文各不相同（防彩虹表/相同密文泄露信息）。
 * <p>
 * 私盐（pepper）：全局私有盐，仅存于应用配置（ai.crypto.private-salt），绝不入库；
 * 即使数据库整体泄露，没有私盐也无法解密出任何明文密钥。
 * <p>
 * 密文格式：Base64( version(1B) + 公盐(16B) + IV(12B) + AES-GCM密文(含128位认证标签) )，
 * AES-256-GCM 为认证加密，密文被篡改会导致解密失败，同时防篡改。
 */
public final class CryptoUtils {

    private static final byte VERSION = 1;
    private static final int SALT_LEN = 16;
    private static final int IV_LEN = 12;
    private static final int KEY_BITS = 256;
    private static final int GCM_TAG_BITS = 128;
    private static final int PBKDF2_ITERATIONS = 30000;
    private static final String CIPHER_TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String KEY_ALGORITHM = "AES";
    private static final String KDF_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private CryptoUtils() {
    }

    /**
     * 加密：随机生成公盐与 IV，PBKDF2(私盐 + 公盐) 派生 AES 密钥后 AES-GCM 加密，
     * 返回 Base64 密文（内含公盐与 IV，解密自包含）。
     */
    public static String encrypt(String plainText, String privateSalt) {
        if (plainText == null || plainText.isEmpty()) {
            return plainText;
        }
        requirePrivateSalt(privateSalt);
        byte[] publicSalt = new byte[SALT_LEN];
        byte[] iv = new byte[IV_LEN];
        SECURE_RANDOM.nextBytes(publicSalt);
        SECURE_RANDOM.nextBytes(iv);
        try {
            SecretKeySpec key = new SecretKeySpec(deriveKey(privateSalt, publicSalt), KEY_ALGORITHM);
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] cipherBytes = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            ByteBuffer buffer = ByteBuffer.allocate(1 + SALT_LEN + IV_LEN + cipherBytes.length);
            buffer.put(VERSION).put(publicSalt).put(iv).put(cipherBytes);
            return Base64.getEncoder().encodeToString(buffer.array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("密钥加密失败", e);
        }
    }

    /**
     * 解密：从密文头部解析出公盐与 IV，PBKDF2(私盐 + 公盐) 派生 AES 密钥后 AES-GCM 解密。
     * 私盐不匹配或密文被篡改时抛出 IllegalStateException。
     */
    public static String decrypt(String cipherText, String privateSalt) {
        if (cipherText == null || cipherText.isEmpty()) {
            return cipherText;
        }
        requirePrivateSalt(privateSalt);
        try {
            byte[] blob = Base64.getDecoder().decode(cipherText);
            if (blob.length < 1 + SALT_LEN + IV_LEN || blob[0] != VERSION) {
                throw new IllegalArgumentException("密文格式不合法");
            }
            ByteBuffer buffer = ByteBuffer.wrap(blob);
            buffer.get(); // version
            byte[] publicSalt = new byte[SALT_LEN];
            byte[] iv = new byte[IV_LEN];
            buffer.get(publicSalt);
            buffer.get(iv);
            byte[] cipherBytes = new byte[buffer.remaining()];
            buffer.get(cipherBytes);
            SecretKeySpec key = new SecretKeySpec(deriveKey(privateSalt, publicSalt), KEY_ALGORITHM);
            Cipher cipher = Cipher.getInstance(CIPHER_TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("密钥解密失败：私盐不匹配或密文已损坏", e);
        }
    }

    /** 密钥派生：PBKDF2-HMAC-SHA256，输入 = 私盐（口令位）+ 公盐（salt 位） */
    private static byte[] deriveKey(String privateSalt, byte[] publicSalt) throws GeneralSecurityException {
        PBEKeySpec spec = new PBEKeySpec(privateSalt.toCharArray(), publicSalt, PBKDF2_ITERATIONS, KEY_BITS);
        try {
            return SecretKeyFactory.getInstance(KDF_ALGORITHM).generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private static void requirePrivateSalt(String privateSalt) {
        if (privateSalt == null || privateSalt.isBlank()) {
            throw new IllegalStateException("未配置密钥加解密私盐（ai.crypto.private-salt）");
        }
    }
}
