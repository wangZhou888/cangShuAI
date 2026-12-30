package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.util.HttpGet;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 联网搜索工具：抓取中文搜索引擎结果页并解析为「标题 + 摘要 + 链接」列表回填给模型，
 * 用于回答模型知识截止后的最新内容（新闻、发布、赛事、价格等）。
 * 双源合并：百度（中文长查询分词准）+ 必应（带时间范围下推，页面结构稳定），
 * 单源被带偏或反爬拦截时另一源仍能出结果——实测「最近50期双色球开奖号码」这类查询
 * 必应会退化成字词释义页，而百度能命中数据站。
 * 时间范围经必应的 filters 参数下推，让「最新」由搜索源保证而非模型自判。
 * 任何网络/解析异常均转为失败 JSON 交回模型，绝不抛出打断整轮对话。
 */
@Slf4j
@Component
public class WebSearchTool implements AgentTool {

    private static final int HTTP_TIMEOUT_MILLIS = 10_000;
    private static final int MAX_BODY_BYTES = 3_000_000;
    /** 回填给模型的条数上限：再多会挤占上下文且边际信息量下降 */
    private static final int MAX_RESULTS = 5;
    private static final int SNIPPET_MAX_LENGTH = 200;
    /** 搜索结果页按浏览器 UA 返回，非浏览器 UA 会拿到精简页/验证页导致解析不到条目 */
    static final String USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            + "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    @Override
    public String name() {
        return "web_search";
    }

    @Override
    public String description() {
        return "搜索互联网上的公开网页内容，用于获取最新信息（新闻、发布、赛事结果、实时价格、近期事件）"
                + "或自己不确定/可能已过时的知识。返回若干条结果的标题、摘要与链接，"
                + "回答时应基于摘要内容作答并给出来源链接。"
                + "摘要只含页面片段：若需要完整列表/表格/接口数据（如多期开奖号码），"
                + "再用 read_webpage 抓取最相关的那条链接。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        return JsonObjectSchema.builder()
                .addStringProperty("query", "搜索关键词，尽量具体，例如：Qoder 最新版本发布内容")
                .addStringProperty("time_range", "时间范围：day（24小时内）、week（一周内）、month（一月内），"
                        + "查询最新新闻时建议指定；不限时留空")
                .required("query")
                .build();
    }

    @Override
    public String execute(String argumentsJson, AiToolContext context) {
        Map<String, String> args = parseArgs(argumentsJson);
        String query = args.get("query");
        if (StringUtils.isBlank(query)) {
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "缺少搜索关键词 query，请补充要检索的内容"));
        }
        List<Map<String, String>> results = merge(
                baiduResults(query),
                bingResults(query, args.get("time_range")));
        if (results.isEmpty()) {
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "未检索到相关网页，可更换更具体的关键词或放宽时间范围后重试"));
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("success", true);
        payload.put("query", query);
        payload.put("timeRange", StringUtils.isBlank(args.get("time_range")) ? "不限" : args.get("time_range"));
        payload.put("count", results.size());
        payload.put("results", results);
        return JsonUtils.toJsonString(payload);
    }

    /** 双源交替取数（百度1、必应1、百度2…），按站点+路径去重，最多 MAX_RESULTS 条 */
    private List<Map<String, String>> merge(List<Map<String, String>> first, List<Map<String, String>> second) {
        List<Map<String, String>> merged = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        int max = Math.max(first.size(), second.size());
        for (int index = 0; index < max && merged.size() < MAX_RESULTS; index++) {
            for (List<Map<String, String>> source : List.of(first, second)) {
                if (index >= source.size()) {
                    continue;
                }
                Map<String, String> candidate = source.get(index);
                if (seen.add(dedupKey(candidate.get("url")))) {
                    merged.add(candidate);
                    if (merged.size() >= MAX_RESULTS) {
                        break;
                    }
                }
            }
        }
        return merged;
    }

    private static String dedupKey(String url) {
        try {
            URI uri = URI.create(url);
            String host = StringUtils.defaultString(uri.getHost()).replace("www.", "");
            String path = StringUtils.defaultString(uri.getPath()).replaceAll("/+$", "");
            return host + path;
        } catch (Exception e) {
            return url;
        }
    }

    private Map<String, String> entry(String title, String url, String snippet) {
        Map<String, String> entry = new LinkedHashMap<>();
        entry.put("title", title);
        entry.put("url", url);
        entry.put("snippet", truncate(snippet));
        return entry;
    }

    /**
     * 百度结果页：先访问首页取 cookie，否则搜索请求会被 302 到 JS 校验页。
     * 取带 data-url 的结果容器（data-url 是真实站点地址，页面里的 href 只是 /link?url= 跳转壳），
     * 摘要用容器正文去掉标题后的残留。
     * 百度对匿名脚本请求时好时坏（命中安全验证页时无任何结果容器），故按尽力而为处理：解不到就返回空由必应兜底。
     */
    private List<Map<String, String>> baiduResults(String query) {
        try {
            Map<String, String> cookies = Jsoup.connect("https://www.baidu.com/")
                    .userAgent(USER_AGENT)
                    .timeout(HTTP_TIMEOUT_MILLIS)
                    .execute()
                    .cookies();
            Map<String, String> params = new LinkedHashMap<>();
            params.put("wd", query.trim());
            params.put("ie", "utf-8");
            Document document = Jsoup.connect(HttpGet.uri("https", "www.baidu.com", "/s", params).toString())
                    .userAgent(USER_AGENT)
                    .cookies(cookies)
                    .timeout(HTTP_TIMEOUT_MILLIS)
                    .maxBodySize(MAX_BODY_BYTES)
                    .get();
            Elements containers = document.select("[data-url]");
            List<Map<String, String>> results = new ArrayList<>();
            for (Element container : containers) {
                Element anchor = container.selectFirst("a.cosc-title-a, .c-title a, h3 a");
                String title = anchor == null ? "" : anchor.text();
                String link = container.attr("data-url");
                if (StringUtils.isBlank(title) || !link.startsWith("http")) {
                    continue;
                }
                results.add(entry(title, link, container.text().replace(title, " ").trim()));
                if (results.size() >= MAX_RESULTS) {
                    break;
                }
            }
            return results;
        } catch (Exception e) {
            log.warn("[AI工具] 百度搜索失败 query={}, error={}", query, e.getMessage());
            return List.of();
        }
    }

    /** 必应结果页：li.b_algo 内 h2>a 取标题与链接，b_caption>p 取摘要；时间范围经 filters 下推 */
    private List<Map<String, String>> bingResults(String query, String timeRange) {
        try {
            Map<String, String> params = new LinkedHashMap<>();
            params.put("q", query.trim());
            String filter = timeFilter(timeRange);
            if (filter != null) {
                params.put("filters", filter);
            }
            Document document = Jsoup.connect(HttpGet.uri("https", "cn.bing.com", "/search", params).toString())
                    .userAgent(USER_AGENT)
                    .timeout(HTTP_TIMEOUT_MILLIS)
                    .maxBodySize(MAX_BODY_BYTES)
                    .get();
            Elements items = document.select("li.b_algo");
            List<Map<String, String>> results = new ArrayList<>();
            for (Element item : items) {
                Element anchor = item.selectFirst("h2 a");
                String link = anchor == null ? null : anchor.attr("href");
                if (anchor == null || !link.startsWith("http")) {
                    continue;
                }
                Element caption = item.selectFirst(".b_caption p");
                if (caption == null) {
                    caption = item.selectFirst("p");
                }
                results.add(entry(anchor.text(), link, caption == null ? "" : caption.text()));
                if (results.size() >= MAX_RESULTS) {
                    break;
                }
            }
            return results;
        } catch (Exception e) {
            log.warn("[AI工具] 必应搜索失败 query={}, error={}", query, e.getMessage());
            return List.of();
        }
    }

    /** 时间范围下推为必应的 filters 表达式（ez1=24小时 / ez2=一周 / ez3=一月） */
    private String timeFilter(String timeRange) {
        if (StringUtils.isBlank(timeRange)) {
            return null;
        }
        return switch (timeRange.trim().toLowerCase()) {
            case "day", "today", "24h" -> "ex1:\"ez1\"";
            case "week" -> "ex1:\"ez2\"";
            case "month" -> "ex1:\"ez3\"";
            default -> null;
        };
    }

    private Map<String, String> parseArgs(String argumentsJson) {
        if (StringUtils.isBlank(argumentsJson)) {
            return Map.of();
        }
        try {
            var root = JsonUtils.getMapper().readTree(argumentsJson);
            Map<String, String> args = new LinkedHashMap<>();
            putIfPresent(args, "query", root.path("query").asString(null));
            putIfPresent(args, "time_range", root.path("time_range").asString(null));
            return args;
        } catch (Exception e) {
            return Map.of();
        }
    }

    private static void putIfPresent(Map<String, String> args, String key, String value) {
        if (StringUtils.isNotBlank(value)) {
            args.put(key, value.trim());
        }
    }

    static String truncate(String text) {
        String cleaned = StringUtils.isNotBlank(text) ? text.trim() : "";
        return cleaned.length() <= SNIPPET_MAX_LENGTH ? cleaned : cleaned.substring(0, SNIPPET_MAX_LENGTH) + "…";
    }
}
