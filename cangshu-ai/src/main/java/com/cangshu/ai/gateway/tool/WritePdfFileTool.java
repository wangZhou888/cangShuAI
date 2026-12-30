package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.service.AiFileStore;
import com.cangshu.ai.gateway.tool.util.DocumentBlocks;
import com.cangshu.ai.gateway.tool.util.PdfFiles;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * PDF 文件生成工具：块结构与 write_office_file 的 .docx 完全一致（{@link DocumentBlocks}），
 * 渲染换成 OpenPDF，落盘与下载地址仍走 {@link AiFileStore}。
 * <p>
 * 单独一个工具而不是给 write_office_file 加 .pdf：PDF 不是 Office 格式，且它只收 blocks 不收 sheets，
 * 契约窄一点模型更少给错参数。中文字体默认非内嵌 CID，可用 font-path 换成内嵌 TTF，见 {@link PdfFiles}。
 */
@Slf4j
@Component
public class WritePdfFileTool implements AgentTool {

    private static final String PDF = "pdf";

    private final AiFileStore fileStore;
    private final String fontPath;

    public WritePdfFileTool(AiFileStore fileStore,
                            @Value("${cangshu.ai.gateway.pdf.font-path:}") String fontPath) {
        this.fileStore = fileStore;
        this.fontPath = fontPath;
    }

    @Override
    public String name() {
        return "write_pdf_file";
    }

    @Override
    public String description() {
        return "生成 PDF(.pdf) 文件并返回可点击下载的地址。用户要「PDF/打印版/定稿/正式排版的报告或说明文档」时调用；"
                + "要可继续编辑的 Word 用 write_office_file(.docx)，要表格数据用 write_office_file(.xlsx)，"
                + "只要 md/txt/csv/json 等纯文本用 write_file。"
                + "参数 blocks 与 docx 完全一致：正文块数组，元素 type 取 heading/paragraph/list/table，"
                + "heading 用 text 与 level(1~6)，paragraph 用 text，list 用 items 与 ordered，table 用 headers 与 rows。"
                + "内容要一次给全，不要写「余下同前」或省略号；PDF 不支持 Markdown 语法与图片，正文只给纯文本。"
                + "返回的 filePath 要原样以 Markdown 链接回复用户，例如 [季度经营分析.pdf](/profile/ai-files/...)，"
                + "不要自行编造地址，也不要把文件内容重复贴进正文。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        return JsonObjectSchema.builder()
                .addStringProperty("filename", "文件名，扩展名必须是 pdf，例如 季度经营分析.pdf")
                .addProperty("blocks", DocumentBlocks.schema("PDF 正文块数组，必填"))
                .required("filename", "blocks")
                .build();
    }

    @Override
    public String execute(String argumentsJson, AiToolContext context) {
        JsonNode args;
        try {
            args = JsonUtils.getMapper().readTree(StringUtils.isBlank(argumentsJson) ? "{}" : argumentsJson);
        } catch (Exception e) {
            return fail("参数不是合法 JSON，请重新调用");
        }
        String filename = args.path("filename").asString(null);
        if (!PDF.equals(AiFileStore.extension(filename))) {
            return fail("本工具只生成 pdf，请把 filename 的扩展名改成 .pdf；"
                    + "Word/Excel 请用 write_office_file，md/txt/csv/json 等纯文本请用 write_file");
        }
        JsonNode blocks = DocumentBlocks.parse(args.path("blocks"));
        if (blocks == null) {
            return fail("缺少参数 blocks：pdf 需要非空的正文块数组（heading/paragraph/list/table）");
        }

        byte[] bytes;
        try {
            bytes = PdfFiles.pdf(blocks, fontPath);
        } catch (ServiceException e) {
            return fail(e.getMessage());
        } catch (RuntimeException e) {
            log.warn("[AI工具] PDF 渲染失败 filename={}, error={}", filename, e.getMessage());
            return fail("PDF 文件生成失败：" + StringUtils.nvl(e.getMessage(), e.getClass().getSimpleName()));
        }

        AiFileStore.Stored stored;
        try {
            stored = fileStore.save(filename, PDF, bytes);
        } catch (IOException e) {
            log.warn("[AI工具] PDF 写入失败 filename={}, error={}", filename, e.getMessage());
            return fail("文件写入失败，请检查服务端上传目录权限与磁盘空间");
        }

        log.info("[AI工具] PDF 已生成 userId={}, file={}, bytes={}, path={}",
                context == null ? null : context.userId(), stored.fileName(), stored.sizeBytes(), stored.filePath());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("fileName", stored.fileName());
        result.put("filePath", stored.filePath());
        result.put("format", PDF);
        result.put("sizeBytes", stored.sizeBytes());
        result.put("blockCount", blocks.size());
        result.put("replyHint", "把 filePath 作为 Markdown 链接回复用户，正文里不要再重复文件内容");
        return JsonUtils.toJsonString(result);
    }

    private static String fail(String message) {
        return JsonUtils.toJsonString(Map.of("success", false, "message", message));
    }
}