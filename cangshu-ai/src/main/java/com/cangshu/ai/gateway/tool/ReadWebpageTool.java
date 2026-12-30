package com.cangshu.ai.gateway.tool;

import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 网页正文读取工具：按 URL 抓取页面文本（或 JSON 接口原文）回填给模型，
 * 补齐 web_search 的短板——搜索摘要只有片段，而「完整列表/表格/接口数据」必须读原文。
 * 典型链路：web_search 找到数据页或接口链接 → read_webpage 取回正文 → 模型从中提取所需条目。
 * 去脚本/样式后取正文文本并截断，避免整站 HTML 挤爆上下文；JSON 响应按原文返回不做解析。
 * 注意：纯前端渲染的页面（如部分彩票站）拿不到数据，此时应改用页面里的服务端接口地址。
 * 异常与拦截统一转为失败 JSON 交回模型，绝不抛出打断整轮对话。
 */
@Slf4j
@Component
public class ReadWebpageTool implements AgentTool {

    private static final int HTTP_TIMEOUT_MILLIS = 12_000;
    private static final int MAX_BODY_BYTES = 5_000_000;
    private static final int DEFAULT_MAX_CHARS = 3_000;
    /** 上限保护：模型可放大读取量，但不许一次灌满上下文 */
    private static final int HARD_MAX_CHARS = 8_000;
    private static final String USER_AGENT = WebSearchTool.USER_AGENT;

    @Override
    public String name() {
        return "read_webpage";
    }

    @Override
    public String description() {
        return "读取指定 URL 的网页正文或 JSON 接口原文。用于 web_search 摘要不够详细时深入取数："
                + "例如需要完整列表、表格、多期开奖数据、文章全文时，把最相关的搜索结果链接（或接口地址）传入本工具。"
                + "参数 url 必须是 http/https 绝对地址；返回正文纯文本（默认 3000 字，最多 8000 字）。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        return JsonObjectSchema.builder()
                .addStringProperty("url", "要读取的页面或接口绝对地址，例如 https://example.com/news/123")
                .addStringProperty("max_chars", "最多返回多少字符，默认 3000，上限 8000")
                .required("url")
                .build();
    }

    @Override
    public String execute(String argumentsJson, AiToolContext context) {
        Map<String, String> args = parseArgs(argumentsJson);
        String url = args.get("url");
        if (StringUtils.isBlank(url)) {
            return JsonUtils.toJsonString(Map.of("success", false, "message", "缺少参数 url"));
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "url 必须是 http/https 绝对地址，收到：" + url));
        }
        int maxChars = parseMaxChars(args.get("max_chars"));
        try {
            String referer = refererOf(url);
            var response = Jsoup.connect(url)
                    .userAgent(USER_AGENT)
                    .header("Accept-Language", "zh-CN,zh;q=0.9")
                    // 部分站点校验来源域，缺 Referer 会被 302 到拦截页
                    .header("Referer", referer)
                    .timeout(HTTP_TIMEOUT_MILLIS)
                    .maxBodySize(MAX_BODY_BYTES)
                    .ignoreContentType(true)
                    .execute();
            int status = response.statusCode();
            String raw = response.body();
            if (status < 200 || status >= 400 || StringUtils.isBlank(raw)) {
                return JsonUtils.toJsonString(Map.of("success", false,
                        "message", "页面读取失败（HTTP " + status + "），可能已失效或需要浏览器渲染",
                        "url", url));
            }
            String contentType = StringUtils.defaultString(response.contentType());
            boolean jsonish = contentType.contains("json")
                    || raw.trim().startsWith("{") || raw.trim().startsWith("[");
            String text;
            String title;
            if (jsonish) {
                text = raw.trim();
                title = "";
            } else {
                Document document = Jsoup.parse(raw, url);
                document.select("script,style,noscript,iframe,svg,header,footer,nav,form,aside,button").remove();
                Elements body = document.select("body");
                text = (body.isEmpty() ? document.text() : body.text()).trim();
                title = document.title();
            }
            int total = text.length();
            boolean truncated = total > maxChars;
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("success", true);
            payload.put("url", url);
            payload.put("kind", jsonish ? "json" : "html");
            if (StringUtils.isNotBlank(title)) {
                payload.put("title", title);
            }
            payload.put("contentLength", total);
            payload.put("truncated", truncated);
            payload.put("content", truncated ? text.substring(0, maxChars) : text);
            return JsonUtils.toJsonString(payload);
        } catch (Exception e) {
            log.warn("[AI工具] 网页读取失败 url={}, error={}", url, e.getMessage());
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "网页读取异常：" + Objects.toString(e.getMessage(), e.getClass().getSimpleName())
                            + "；若该页面为前端渲染，请改用其服务端接口地址",
                    "url", url));
        }
    }

    /** 取站点根地址作为 Referer（多数校验来源的站点接受同源 Referer） */
    private static String refererOf(String url) {
        try {
            URI uri = URI.create(url);
            if (uri.getHost() == null) {
                return url;
            }
            return uri.getScheme() + "://" + uri.getHost() + "/";
        } catch (Exception e) {
            return url;
        }
    }

    private static int parseMaxChars(String value) {
        if (StringUtils.isBlank(value)) {
            return DEFAULT_MAX_CHARS;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            return Math.min(Math.max(parsed, 200), HARD_MAX_CHARS);
        } catch (NumberFormatException e) {
            return DEFAULT_MAX_CHARS;
        }
    }

    private Map<String, String> parseArgs(String argumentsJson) {
        if (StringUtils.isBlank(argumentsJson)) {
            return Map.of();
        }
        try {
            var root = JsonUtils.getMapper().readTree(argumentsJson);
            Map<String, String> args = new LinkedHashMap<>();
            String url = root.path("url").asString(null);
            if (StringUtils.isNotBlank(url)) {
                args.put("url", url.trim());
            }
            String maxChars = root.path("max_chars").asString(null);
            if (StringUtils.isNotBlank(maxChars)) {
                args.put("max_chars", maxChars.trim());
            }
            return args;
        } catch (Exception e) {
            return Map.of();
        }
    }
}
