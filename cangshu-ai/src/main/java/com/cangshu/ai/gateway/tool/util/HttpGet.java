package com.cangshu.ai.gateway.tool.util;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 工具层 HTTP GET 封装：JDK HttpClient 直连，无第三方依赖。
 * 提供进程内简单轮转降级（rotateFailed）：外网 API 偶发失败时轮换多个备源，
 * 全部失败返回 null 由调用方优雅处理，绝不把网络异常抛给模型链路。
 */
public final class HttpGet {

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** 连续失败计数（仅诊断参考，不做熔断） */
    private static final AtomicInteger ROTATION_FAILURES = new AtomicInteger();

    private HttpGet() {
    }

    /** 单地址 GET，非 200 或异常返回 null */
    public static String get(String url, int timeoutSeconds) {
        return get(URI.create(url), timeoutSeconds);
    }

    /** URI GET（供轮转降级传入重建后的 URI），非 200 或异常返回 null */
    public static String get(URI uri, int timeoutSeconds) {
        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .GET()
                    .timeout(Duration.ofSeconds(Math.max(1, timeoutSeconds)))
                    .header("User-Agent", "cangshu-ai-agent-tool")
                    .build();
            HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                ROTATION_FAILURES.incrementAndGet();
                return null;
            }
            return response.body();
        } catch (Exception e) {
            ROTATION_FAILURES.incrementAndGet();
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            return null;
        }
    }

    /** 构建 GET 地址：scheme://authority?query（query 值为 null 的条目跳过，UTF-8 编码） */
    public static URI uri(String scheme, String host, String path, Map<String, String> query) {
        StringBuilder url = new StringBuilder(scheme).append("://").append(host);
        if (path != null && !path.isEmpty()) {
            url.append(path);
        }
        boolean first = true;
        for (Map.Entry<String, String> entry : query.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            url.append(first ? '?' : '&');
            first = false;
            url.append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                    .append('=')
                    .append(URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8));
        }
        return URI.create(url.toString());
    }

    /** 轮转失败计数（诊断/日志用） */
    public static int rotationFailures() {
        return ROTATION_FAILURES.get();
    }
}
