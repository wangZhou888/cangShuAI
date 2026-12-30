package com.cangshu.ai.gateway.tool.util;

import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.model.chat.request.json.JsonArraySchema;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import dev.langchain4j.model.chat.request.json.JsonSchemaElement;
import dev.langchain4j.model.chat.request.json.JsonStringSchema;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * 块文档模型：Word（{@link OfficeFiles#docx}）与 PDF（{@link PdfFiles#pdf}）共用同一套 blocks 结构、
 * 参数 schema 与限额，两边只是渲染器不同——限额分家迟早出现「Word 收得下、PDF 炸堆」的不一致。
 * <p>
 * 结构错误一律抛 {@link ServiceException}（中文、可操作），由工具转成 success:false 的 JSON 交回模型改参重试。
 */
public final class DocumentBlocks {

    /** 块数与「段落 + 列表项 + 表格单元格」总量 */
    public static final int MAX_BLOCKS = 1_000;
    public static final int MAX_CELLS = 50_000;
    public static final int MAX_TABLE_ROWS = 500;
    public static final int MAX_TABLE_COLS = 30;
    public static final int MAX_LIST_ITEMS = 500;
    public static final int MAX_TEXT_CHARS = 20_000;
    /** 标题字号（pt），按 1~6 级递减 */
    public static final int[] HEADING_FONT_SIZE = {22, 18, 16, 14, 13, 12};

    private DocumentBlocks() {
    }

    /** 工具参数里的 blocks 数组 schema（write_office_file 的 .docx 与 write_pdf_file 共用） */
    public static JsonArraySchema schema(String description) {
        JsonSchemaElement strings = JsonArraySchema.builder()
                .items(JsonStringSchema.builder().build()).build();
        JsonSchemaElement rows = JsonArraySchema.builder()
                .description("二维数组，每行是一组单元格文本").items(strings).build();
        JsonSchemaElement block = JsonObjectSchema.builder()
                .description("正文块")
                .addEnumProperty("type", List.of("heading", "paragraph", "list", "table"), "块类型")
                .addStringProperty("text", "heading/paragraph 的文本，可含换行")
                .addIntegerProperty("level", "heading 级别 1~6，默认 1")
                .addBooleanProperty("ordered", "list 是否用 1. 2. 编号，默认 false（圆点）")
                .addProperty("items", JsonArraySchema.builder()
                        .description("list 的条目文本").items(JsonStringSchema.builder().build()).build())
                .addProperty("headers", JsonArraySchema.builder()
                        .description("table 表头，可省略").items(JsonStringSchema.builder().build()).build())
                .addProperty("rows", JsonArraySchema.builder()
                        .description("table 数据行").items(rows).build())
                .required("type")
                .build();
        return JsonArraySchema.builder().description(description).items(block).build();
    }

    /** 模型有时把数组双重编码成 JSON 字符串，这里一并认；不是数组就返回 null 让调用方报缺参 */
    public static JsonNode parse(JsonNode node) {
        if (node != null && node.isArray()) {
            return node;
        }
        if (node == null || !node.isTextual() || StringUtils.isBlank(node.asString())) {
            return null;
        }
        try {
            JsonNode parsed = JsonUtils.getMapper().readTree(node.asString());
            return parsed.isArray() ? parsed : null;
        } catch (Exception e) {
            return null;
        }
    }

    /** 渲染前的统一校验：必须是非空数组且不超块数上限 */
    public static JsonNode require(JsonNode blocks) {
        JsonNode items = array(blocks, "blocks 必须是数组（heading/paragraph/list/table）");
        if (items.isEmpty()) {
            throw new ServiceException("blocks 不能为空");
        }
        if (items.size() > MAX_BLOCKS) {
            throw new ServiceException("文档块数超过上限 " + MAX_BLOCKS + "，请精简或拆成多个文件");
        }
        return items;
    }

    public static int level(JsonNode block) {
        return Math.min(Math.max(block.path("level").asInt(1), 1), HEADING_FONT_SIZE.length);
    }

    /** 列表条目：校验数组、非空与条数上限 */
    public static JsonNode listItems(JsonNode block) {
        JsonNode items = array(block.path("items"), "list 块需要 items 数组");
        if (items.isEmpty()) {
            throw new ServiceException("list 块的 items 不能为空");
        }
        if (items.size() > MAX_LIST_ITEMS) {
            throw new ServiceException("单个列表项数超过上限 " + MAX_LIST_ITEMS + "，请拆分");
        }
        return items;
    }

    /** 表格数据行：校验数组、非空与行数上限（大表引导去 Excel） */
    public static JsonNode tableRows(JsonNode block) {
        JsonNode rows = array(block.path("rows"), "table 块需要 rows 二维数组");
        if (rows.isEmpty()) {
            throw new ServiceException("table 块的 rows 不能为空");
        }
        if (rows.size() > MAX_TABLE_ROWS) {
            throw new ServiceException("单个表格行数超过上限 " + MAX_TABLE_ROWS + "，请改用 xlsx（sheets）承载大表");
        }
        return rows;
    }

    public static int columnsOf(JsonNode headers, JsonNode rows, int maxColumns, String label) {
        int columns = headers.isArray() ? headers.size() : 0;
        for (JsonNode row : rows) {
            if (!row.isArray()) {
                throw new ServiceException(label + "的每一行必须是数组");
            }
            columns = Math.max(columns, row.size());
        }
        if (columns == 0) {
            throw new ServiceException(label + "没有任何列");
        }
        if (columns > maxColumns) {
            throw new ServiceException(label + "列数超过上限 " + maxColumns + "，请精简");
        }
        return columns;
    }

    public static JsonNode array(JsonNode node, String message) {
        if (node == null || !node.isArray()) {
            throw new ServiceException(message);
        }
        return node;
    }

    public static String requireText(JsonNode node, String blockType) {
        String value = text(node);
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(blockType + " 块缺少 text 内容");
        }
        if (value.length() > MAX_TEXT_CHARS) {
            throw new ServiceException(blockType + " 文本超过 " + MAX_TEXT_CHARS + " 字符，请拆成多个块");
        }
        return value;
    }

    /** 模型偶尔把数字/布尔当文本给，统一转成字符串；对象与数组不该出现在文本位，原样落字便于排查 */
    public static String text(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return "";
        }
        return node.isTextual() ? node.asString() : node.toString();
    }

    public static String message(Exception e) {
        return StringUtils.nvl(e.getMessage(), e.getClass().getSimpleName());
    }
}