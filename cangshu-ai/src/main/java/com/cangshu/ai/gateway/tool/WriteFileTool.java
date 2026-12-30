package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.service.AiFileStore;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * 文件写入工具：把模型整理好的成篇内容落成本地文件，回一个 /profile/... 下载地址。
 * <p>
 * 存在的理由是对话气泡装不下「一份完整交付物」——几十期开奖表、几千行明细、长篇报告写在正文里
 * 既刷不动也复制不整齐，用户真正想要的是一个能下载保存的文件。所以约定很明确：
 * 内容一次写进 content，正文里只留链接。要 Word/Excel 走 {@link WriteOfficeFileTool}，要 PDF 走 {@link WritePdfFileTool}。
 * <p>
 * 类型白名单只放纯文本，刻意不含 html/htm/svg：{@code /profile/**} 与后台同源且匿名可访问，
 * 让模型往本站点写一段可执行脚本等于给其他登录态用户开了存储 XSS 的口子。
 * 落盘位置与文件名清洗统一交给 {@link AiFileStore}。
 */
@Slf4j
@Component
public class WriteFileTool implements AgentTool {

    /** 单文件内容上限：模型一次生成的量级远小于此，超限说明它想塞进来的不是「一份文档」 */
    private static final int MAX_CONTENT_CHARS = 200_000;
    private static final String DEFAULT_EXTENSION = "md";
    /** markdown 是模型最常写的拼法，归一到 md */
    private static final Map<String, String> EXTENSION_ALIAS = Map.of("markdown", DEFAULT_EXTENSION);
    /** 只允许纯文本类产物，理由见类注释 */
    private static final Set<String> ALLOWED_EXTENSION = Set.of(
            "md", "txt", "csv", "json", "yml", "yaml", "xml", "sql", "log");

    private final AiFileStore fileStore;

    public WriteFileTool(AiFileStore fileStore) {
        this.fileStore = fileStore;
    }

    @Override
    public String name() {
        return "write_file";
    }

    @Override
    public String description() {
        return "把整理好的内容写成纯文本文件保存下来，返回可点击下载的文件地址。用户提出「整理成文档/导出文件/生成报告/"
                + "保存为 md 或 csv/给我一份可直接使用的文件」这类要拿到一个文件的需要时调用；"
                + "用户明确要 Word/docx 或 Excel/xlsx 时改用 write_office_file，要 PDF 时改用 write_pdf_file。"
                + "参数 filename 是文件名（建议带扩展名，可选 md/txt/csv/json/yml/xml/sql/log），"
                + "content 是文件的完整内容（Markdown 或纯文本），必须一次写全，不能只写片段或省略号。"
                + "返回的 filePath 要原样以 Markdown 链接回复用户，例如 [双色球近50期分析.md](/profile/ai-files/...)，"
                + "切勿自行编造或改写地址；文件内容不要重复贴进回复正文。"
                + "用户只想在对话里看结论时不要调用本工具。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        return JsonObjectSchema.builder()
                .addStringProperty("filename", "文件名，例如 双色球近50期分析.md、销售明细.csv；扩展名限 "
                        + "md/txt/csv/json/yml/xml/sql/log，留空扩展名时按 md 保存")
                .addStringProperty("content", "文件完整内容（Markdown 或纯文本），一次写全，不要留片段")
                .required("filename", "content")
                .build();
    }

    @Override
    public String execute(String argumentsJson, AiToolContext context) {
        JsonNode args;
        try {
            args = JsonUtils.getMapper().readTree(StringUtils.isBlank(argumentsJson) ? "{}" : argumentsJson);
        } catch (Exception e) {
            return JsonUtils.toJsonString(Map.of("success", false, "message", "参数不是合法 JSON，请重新调用"));
        }
        String content = args.path("content").asString(null);
        if (StringUtils.isBlank(content)) {
            return JsonUtils.toJsonString(Map.of("success", false, "message", "缺少参数 content：文件内容不能为空"));
        }
        if (content.length() > MAX_CONTENT_CHARS) {
            return JsonUtils.toJsonString(Map.of("success", false, "message",
                    "文件内容过长（" + content.length() + " 字符），上限 " + MAX_CONTENT_CHARS
                            + " 字符，请精简或拆成多个文件后重试"));
        }
        String filename = args.path("filename").asString(null);
        String extension = extensionOf(filename);
        if (extension == null) {
            return JsonUtils.toJsonString(Map.of("success", false, "message",
                    "不支持的文件类型，仅支持 " + String.join("/", ALLOWED_EXTENSION) + "，请改文件名后重试"));
        }

        // 末尾补一个换行，文本文件在编辑器里打开才不会最后一行黏着提示符
        String text = content.endsWith("\n") ? content : content + "\n";
        AiFileStore.Stored stored;
        try {
            stored = fileStore.save(filename, extension, text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            log.warn("[AI工具] 文件写入失败 filename={}, error={}", filename, e.getMessage());
            return JsonUtils.toJsonString(Map.of("success", false,
                    "message", "文件写入失败，请检查服务端上传目录权限与磁盘空间"));
        }

        log.info("[AI工具] 文件已写入 userId={}, file={}, chars={}, path={}",
                context == null ? null : context.userId(), stored.fileName(), text.length(), stored.filePath());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("fileName", stored.fileName());
        result.put("filePath", stored.filePath());
        result.put("charCount", text.length());
        result.put("sizeBytes", stored.sizeBytes());
        result.put("replyHint", "把 filePath 作为 Markdown 链接回复用户，正文里不要再重复文件内容");
        return JsonUtils.toJsonString(result);
    }

    /** 取文件名末段后判扩展名；无扩展名按 md，未知扩展名返回 null 由调用方拒绝 */
    private static String extensionOf(String filename) {
        String extension = AiFileStore.extension(filename);
        if (extension.isEmpty()) {
            return DEFAULT_EXTENSION;
        }
        extension = EXTENSION_ALIAS.getOrDefault(extension, extension);
        return ALLOWED_EXTENSION.contains(extension) ? extension : null;
    }
}
