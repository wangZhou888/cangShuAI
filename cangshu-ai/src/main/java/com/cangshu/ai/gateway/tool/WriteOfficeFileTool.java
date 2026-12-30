package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.service.AiFileStore;
import com.cangshu.ai.gateway.tool.util.DocumentBlocks;
import com.cangshu.ai.gateway.tool.util.OfficeFiles;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import dev.langchain4j.model.chat.request.json.JsonSchemaElement;
import dev.langchain4j.model.chat.request.json.JsonStringSchema;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Office 文件生成工具：模型给结构，POI 出二进制，落盘与下载地址复用 {@link AiFileStore}。
 * <p>
 * 与 {@link WriteFileTool} 的分工按「交付物格式」切：纯文本（md/csv/json…）走 write_file，
 * Word/Excel 走本工具——因为 OOXML 是 zip 包，模型自己写字节几乎必然产出打不开的文件，
 * 只能由它给结构化内容（Word 的块数组、Excel 的工作表数组），Java 侧渲染。
 * <p>
 * 扩展名由 filename 决定，两种格式各收各的参数：.docx 用 blocks，.xlsx 用 sheets。
 * 结构不合法、超限额一律回 success:false 的中文提示，由模型改参重试，不打断整轮对话。
 */
@Slf4j
@Component
public class WriteOfficeFileTool implements AgentTool {

    private static final String WORD = "docx";
    private static final String EXCEL = "xlsx";

    private final AiFileStore fileStore;

    public WriteOfficeFileTool(AiFileStore fileStore) {
        this.fileStore = fileStore;
    }

    @Override
    public String name() {
        return "write_office_file";
    }

    @Override
    public String description() {
        return "生成 Word(.docx) 或 Excel(.xlsx) 文件并返回可点击下载的地址。用户要「Word 文档/报告 docx/"
                + "Excel 表格/xlsx/可编辑的表格文件」时调用；只要 md/txt/csv/json 等纯文本文件时用 write_file，"
                + "要 PDF（打印版、定稿不可编辑）时用 write_pdf_file。"
                + "filename 的扩展名决定格式：.docx 必须给 blocks（正文块数组，元素 type 取 heading/paragraph/list/table），"
                + ".xlsx 必须给 sheets（工作表数组，每项含 name、headers、rows 二维数组）。"
                + "内容要一次给全，不要写「余下同前」或省略号；数字单元格直接给数字字符串，"
                + "编号类（如 01、2026001）保持原样以免丢前导零。"
                + "返回的 filePath 要原样以 Markdown 链接回复用户，例如 [季度经营分析.docx](/profile/ai-files/...)，"
                + "不要自行编造地址，也不要把文件内容重复贴进正文。";
    }

    @Override
    public JsonObjectSchema paramSchema() {
        JsonSchemaElement strings = JsonArraySchema.builder()
                .items(JsonStringSchema.builder().build()).build();
        JsonSchemaElement rows = JsonArraySchema.builder()
                .description("二维数组，每行是一组单元格文本").items(strings).build();
        JsonSchemaElement sheet = JsonObjectSchema.builder()
                .description("Excel 工作表")
                .addStringProperty("name", "工作表名，最多 31 字，不能含 \\ / ? * [ ] :")
                .addProperty("headers", JsonArraySchema.builder()
                        .description("表头行，可省略").items(JsonStringSchema.builder().build()).build())
                .addProperty("rows", JsonArraySchema.builder()
                        .description("数据行，二维数组").items(rows).build())
                .required("rows")
                .build();
        return JsonObjectSchema.builder()
                .addStringProperty("filename", "文件名，扩展名必须是 docx 或 xlsx，例如 季度经营分析.docx、销售明细.xlsx")
                .addProperty("blocks", DocumentBlocks.schema("Word 正文块数组，filename 为 .docx 时必填"))
                .addProperty("sheets", JsonArraySchema.builder()
                        .description("Excel 工作表数组，filename 为 .xlsx 时必填").items(sheet).build())
                .required("filename")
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
        String extension = extensionOf(filename);
        if (extension == null) {
            return fail("仅支持 docx（Word）与 xlsx（Excel），请把 filename 改成这两种扩展名；"
                    + "md/txt/csv/json 等纯文本文件请改用 write_file，PDF 请改用 write_pdf_file");
        }
        boolean word = WORD.equals(extension);
        JsonNode content = DocumentBlocks.parse(args.path(word ? "blocks" : "sheets"));
        if (content == null) {
            return fail(word
                    ? "缺少参数 blocks：docx 需要非空的正文块数组（heading/paragraph/list/table）"
                    : "缺少参数 sheets：xlsx 需要非空的工作表数组（每项含 name/headers/rows）");
        }

        byte[] bytes;
        try {
            bytes = word ? OfficeFiles.docx(content) : OfficeFiles.xlsx(content);
        } catch (ServiceException e) {
            return fail(e.getMessage());
        } catch (RuntimeException e) {
            log.warn("[AI工具] Office 文件渲染失败 filename={}, error={}", filename, e.getMessage());
            return fail("Office 文件生成失败：" + StringUtils.nvl(e.getMessage(), e.getClass().getSimpleName()));
        }

        AiFileStore.Stored stored;
        try {
            stored = fileStore.save(filename, extension, bytes);
        } catch (IOException e) {
            log.warn("[AI工具] Office 文件写入失败 filename={}, error={}", filename, e.getMessage());
            return fail("文件写入失败，请检查服务端上传目录权限与磁盘空间");
        }

        log.info("[AI工具] Office 文件已生成 userId={}, file={}, bytes={}, path={}",
                context == null ? null : context.userId(), stored.fileName(), stored.sizeBytes(), stored.filePath());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("fileName", stored.fileName());
        result.put("filePath", stored.filePath());
        result.put("format", extension);
        result.put("sizeBytes", stored.sizeBytes());
        if (word) {
            result.put("blockCount", content.size());
        } else {
            result.put("sheetCount", content.size());
            result.put("rowCount", rowCount(content));
        }
        result.put("replyHint", "把 filePath 作为 Markdown 链接回复用户，正文里不要再重复文件内容");
        return JsonUtils.toJsonString(result);
    }

    private static int rowCount(JsonNode sheets) {
        int rows = 0;
        for (JsonNode sheet : sheets) {
            JsonNode sheetRows = sheet.path("rows");
            rows += sheetRows.isArray() ? sheetRows.size() : 0;
        }
        return rows;
    }

    /** 只认 docx/xlsx（doc/xls 老格式不生成，避免用户拿到兼容模式文件） */
    private static String extensionOf(String filename) {
        String extension = AiFileStore.extension(filename);
        return WORD.equals(extension) || EXCEL.equals(extension) ? extension : null;
    }

    private static String fail(String message) {
        return JsonUtils.toJsonString(Map.of("success", false, "message", message));
    }
}
