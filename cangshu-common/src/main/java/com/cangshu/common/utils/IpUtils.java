package com.cangshu.common.utils;

import jakarta.servlet.http.HttpServletRequest;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * IP 工具。
 */
public class IpUtils {

    private static final String UNKNOWN = "unknown";
    private static final String LOCALHOST_V6 = "0:0:0:0:0:0:0:1";
    private static final String LOCALHOST_V4 = "127.0.0.1";

    public static String getIpAddr(HttpServletRequest request) {
        if (request == null) {
            return UNKNOWN;
        }
        String ip = request.getHeader("X-Forwarded-For");
        if (isInvalid(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (isInvalid(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (isInvalid(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (isInvalid(ip)) {
            ip = request.getHeader("HTTP_CLIENT_IP");
        }
        if (isInvalid(ip)) {
            ip = request.getRemoteAddr();
        }
        // 多级代理取首个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        if (LOCALHOST_V6.equals(ip)) {
            ip = LOCALHOST_V4;
        }
        return ip;
    }

    /** 读取当前请求 IP（异步场景请在请求线程内调用） */
    public static String getIpAddr() {
        return getIpAddr(ServletUtils.getRequest());
    }

    private static boolean isInvalid(String ip) {
        return StringUtils.isBlank(ip) || UNKNOWN.equalsIgnoreCase(ip);
    }

    /** 是否内网 IP */
    public static boolean internalIp(String ip) {
        byte[] addr = textToNumericFormatV4(ip);
        return addr != null && (internalIp(addr) || LOCALHOST_V4.equals(ip));
    }

    private static boolean internalIp(byte[] addr) {
        final byte b0 = addr[0];
        final byte b1 = addr[1];
        final byte section1 = 0x0A;
        final byte section2 = (byte) 0xAC;
        final byte section3 = (byte) 0xC0;
        // 10.x
        if (b0 == section1) {
            return true;
        }
        // 172.16 - 172.31
        if (b0 == section2 && b1 >= 16 && b1 <= 31) {
            return true;
        }
        // 192.168.x
        return b0 == section3 && b1 == (byte) 0xA8;
    }

    private static byte[] textToNumericFormatV4(String text) {
        String[] parts = text.split("\\.");
        if (parts.length != 4) {
            return null;
        }
        byte[] bytes = new byte[4];
        try {
            for (int i = 0; i < 4; i++) {
                int value = Integer.parseInt(parts[i]);
                if (value < 0 || value > 255) {
                    return null;
                }
                bytes[i] = (byte) value;
            }
        } catch (NumberFormatException e) {
            return null;
        }
        return bytes;
    }

    public static String getHostIp() {
        try {
            return InetAddress.getLocalHost().getHostAddress();
        } catch (UnknownHostException e) {
            return LOCALHOST_V4;
        }
    }

    public static String getHostName() {
        try {
            return InetAddress.getLocalHost().getHostName();
        } catch (UnknownHostException e) {
            return "未知";
        }
    }
}