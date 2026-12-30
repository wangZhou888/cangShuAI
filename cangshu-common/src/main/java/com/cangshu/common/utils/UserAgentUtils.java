package com.cangshu.common.utils;

/**
 * User-Agent 解析：浏览器与操作系统识别（登录日志、在线用户共用）。
 */
public final class UserAgentUtils {

    private UserAgentUtils() {
    }

    public static String getBrowser(String userAgent) {
        if (StringUtils.isBlank(userAgent)) {
            return "未知";
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("edg")) {
            return "Edge";
        }
        if (ua.contains("chrome") && !ua.contains("chromium")) {
            return "Chrome";
        }
        if (ua.contains("firefox")) {
            return "Firefox";
        }
        if (ua.contains("safari")) {
            return "Safari";
        }
        if (ua.contains("opera") || ua.contains("opr")) {
            return "Opera";
        }
        return "未知";
    }

    public static String getOs(String userAgent) {
        if (StringUtils.isBlank(userAgent)) {
            return "未知";
        }
        String ua = userAgent.toLowerCase();
        if (ua.contains("windows")) {
            return "Windows";
        }
        if (ua.contains("mac os") || ua.contains("macintosh")) {
            return "macOS";
        }
        if (ua.contains("android")) {
            return "Android";
        }
        if (ua.contains("iphone") || ua.contains("ipad")) {
            return "iOS";
        }
        if (ua.contains("linux")) {
            return "Linux";
        }
        return "未知";
    }
}