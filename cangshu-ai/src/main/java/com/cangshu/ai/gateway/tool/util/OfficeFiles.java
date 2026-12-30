package com.cangshu.ai.gateway.tool.util;

import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import tools.jackson.databind.JsonNode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 结构化内容 → Office 文件（POI 渲染，依赖已由 cangshu-common 传递进来）。
 * <p>
 * 为什么不让模型直接写 docx/xlsx：OOXML 是 zip 包，纯 token 生成几乎必然产出打不开的文件，
 * 所以模型只负责给结构（Word 的块数组、Excel 的工作表数组），二进制由这里生成。
 * <p>
 * Word 的块结构与限额见 {@link DocumentBlocks}（与 PDF 共用）；Excel 的工作表限额在本类。
 * 所有结构错误都抛 {@link ServiceException}（中文、可操作），由工具转成 success:false 的 JSON 交回模型，
 * 绝不把 POI 的原始异常文本甩给用户。限额是为了兜住「模型一口气要一张 50 万格的表」把堆打满。
 */
public final class OfficeFiles {

    /** Excel：工作表数、单表行列、跨表单元格总量 */
    private static final int MAX_SHEETS = 10;
    private static final int MAX_SHEET_ROWS = 20_000;
    private static final int MAX_SHEET_COLS = 100;
    private static final int MAX_XLSX_CELLS = 200_000;
    /** Excel 单元格字符硬上限 */
    private static final int MAX_CELL_CHARS = 32_767;
    private static final int MAX_SHEET_NAME_CHARS = 31;
    /** 只有「无前导零的十进制数」才当数值写入，红球 01、期号 2026001 这类编码保持文本 */
    private static final Pattern NUMERIC = Pattern.compile("-?(0|[1-9]\\d*)(\\.\\d+)?");
    /** 超过 15 位有效数字转 double 会丢精度（身份证、长编号），一律按文本存 */
    private static final int MAX_NUMERIC_DIGITS = 15;

    private OfficeFiles() {
    }

    /** Word：blocks 为 heading/paragraph/list/table 块数组 */
    public static byte[] docx(JsonNode blocks) {
        JsonNode items = DocumentBlocks.require(blocks);
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            int cells = 0;
            for (JsonNode block : items) {
                String type = DocumentBlocks.text(block.path("type"));
                cells += switch (type) {
                    case "heading" -> heading(document, block);
                    case "paragraph" -> paragraph(document,
                            DocumentBlocks.requireText(block.path("text"), "paragraph"), false);
                    case "list" -> list(document, block);
                    case "table" -> table(document, block);
                    default -> throw new ServiceException(
                            "不支持的块类型【" + type + "】，可选 heading/paragraph/list/table");
                };
                if (cells > DocumentBlocks.MAX_CELLS) {
                    throw new ServiceException("文档内容超过上限（" + DocumentBlocks.MAX_CELLS
                            + " 个段落/单元格），请精简或拆分");
                }
            }
            document.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new ServiceException("Word 文件生成失败：" + DocumentBlocks.message(e));
        }
    }

    /** Excel：sheets 为 [{name, headers, rows}] 数组 */
    public static byte[] xlsx(JsonNode sheets) {
        JsonNode items = DocumentBlocks.array(sheets, "xlsx 需要 sheets 数组（每项含 name/headers/rows）");
        if (items.isEmpty()) {
            throw new ServiceException("xlsx 的 sheets 不能为空");
        }
        if (items.size() > MAX_SHEETS) {
            throw new ServiceException("工作表数量超过上限 " + MAX_SHEETS + "，请合并或拆成多个文件");
        }
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle headerStyle = headerStyle(workbook);
            Set<String> usedNames = new HashSet<>();
            int totalCells = 0;
            int index = 0;
            for (JsonNode node : items) {
                index++;
                JsonNode headers = node.path("headers");
                JsonNode rows = DocumentBlocks.array(node.path("rows"), "工作表的 rows 必须是二维数组");
                boolean hasHeader = headers.isArray() && !headers.isEmpty();
                if (rows.isEmpty() && !hasHeader) {
                    throw new ServiceException("第 " + index + " 个工作表没有任何内容");
                }
                if (rows.size() > MAX_SHEET_ROWS) {
                    throw new ServiceException("单个工作表行数超过上限 " + MAX_SHEET_ROWS + "，请拆分");
                }
                String name = sheetName(DocumentBlocks.text(node.path("name")), index, usedNames);
                Sheet sheet = workbook.createSheet(name);
                int columns = DocumentBlocks.columnsOf(headers, rows, MAX_SHEET_COLS, "工作表【" + name + "】");
                int[] widths = new int[columns];
                int rowIndex = 0;
                if (hasHeader) {
                    Row headerRow = sheet.createRow(0);
                    for (int c = 0; c < columns; c++) {
                        String value = c < headers.size() ? DocumentBlocks.text(headers.get(c)) : "";
                        Cell cell = headerRow.createCell(c);
                        cell.setCellValue(value);
                        cell.setCellStyle(headerStyle);
                        widths[c] = displayWidth(value);
                    }
                    // 表头冻结，长表滚动时列名还在
                    sheet.createFreezePane(0, 1);
                    rowIndex = 1;
                }
                for (JsonNode row : rows) {
                    Row excelRow = sheet.createRow(rowIndex++);
                    for (int c = 0; c < columns; c++) {
                        String value = c < row.size() ? DocumentBlocks.text(row.get(c)) : "";
                        if (value.length() > MAX_CELL_CHARS) {
                            throw new ServiceException("单元格内容超过 Excel 上限 " + MAX_CELL_CHARS + " 字符，请精简");
                        }
                        Cell cell = excelRow.createCell(c);
                        if (isNumeric(value)) {
                            cell.setCellValue(Double.parseDouble(value));
                        } else {
                            cell.setCellValue(value);
                        }
                        widths[c] = Math.max(widths[c], displayWidth(value));
                        totalCells++;
                    }
                    if (totalCells > MAX_XLSX_CELLS) {
                        throw new ServiceException("表格单元格总数超过上限 " + MAX_XLSX_CELLS + "，请精简或拆成多个文件");
                    }
                }
                for (int c = 0; c < columns; c++) {
                    sheet.setColumnWidth(c, Math.min(60, Math.max(8, widths[c] + 2)) * 256);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new ServiceException("Excel 文件生成失败：" + DocumentBlocks.message(e));
        }
    }

    private static int heading(XWPFDocument document, JsonNode block) {
        int level = DocumentBlocks.level(block);
        XWPFParagraph paragraph = document.createParagraph();
        paragraph.setSpacingBefore(160);
        paragraph.setSpacingAfter(80);
        XWPFRun run = paragraph.createRun();
        run.setBold(true);
        // 不用 setStyle("Heading1")：默认模板没有 styles.xml 里的样式定义，标题会看不出层级
        run.setFontSize(DocumentBlocks.HEADING_FONT_SIZE[level - 1]);
        writeText(run, DocumentBlocks.requireText(block.path("text"), "heading"));
        return 1;
    }

    private static int paragraph(XWPFDocument document, String text, boolean indented) {
        XWPFParagraph paragraph = document.createParagraph();
        if (indented) {
            paragraph.setIndentationLeft(360);
        }
        writeText(paragraph.createRun(), text);
        return 1;
    }

    /** 列表用「• / 1. 」前缀 + 左缩进实现：真正的 Word 编号要写 numbering.xml，收益不值那份复杂度 */
    private static int list(XWPFDocument document, JsonNode block) {
        JsonNode items = DocumentBlocks.listItems(block);
        boolean ordered = block.path("ordered").asBoolean(false);
        int order = 1;
        for (JsonNode item : items) {
            paragraph(document, (ordered ? (order++) + ". " : "• ") + DocumentBlocks.text(item), true);
        }
        return items.size();
    }

    private static int table(XWPFDocument document, JsonNode block) {
        JsonNode headers = block.path("headers");
        JsonNode rows = DocumentBlocks.tableRows(block);
        boolean hasHeader = headers.isArray() && !headers.isEmpty();
        int columns = DocumentBlocks.columnsOf(headers, rows, DocumentBlocks.MAX_TABLE_COLS, "表格");
        XWPFTable table = document.createTable(rows.size() + (hasHeader ? 1 : 0), columns);
        table.setWidth("100%");
        borders(table);
        int rowIndex = 0;
        if (hasHeader) {
            fillRow(table.getRow(0), headers, columns, true);
            rowIndex = 1;
        }
        for (JsonNode row : rows) {
            fillRow(table.getRow(rowIndex++), row, columns, false);
        }
        return (rows.size() + (hasHeader ? 1 : 0)) * columns;
    }

    private static void fillRow(XWPFTableRow row, JsonNode values, int columns, boolean header) {
        for (int c = 0; c < columns; c++) {
            XWPFTableCell cell = row.getCell(c);
            XWPFRun run = cell.getParagraphs().getFirst().createRun();
            if (header) {
                run.setBold(true);
                cell.setColor("F2F2F2");
            }
            writeText(run, c < values.size() ? DocumentBlocks.text(values.get(c)) : "");
        }
    }

    /** 默认表格无边框，打印/预览时看不出格子，六条边都补上浅灰细线 */
    private static void borders(XWPFTable table) {
        XWPFTable.XWPFBorderType type = XWPFTable.XWPFBorderType.SINGLE;
        table.setTopBorder(type, 4, 0, "BFBFBF");
        table.setBottomBorder(type, 4, 0, "BFBFBF");
        table.setLeftBorder(type, 4, 0, "BFBFBF");
        table.setRightBorder(type, 4, 0, "BFBFBF");
        table.setInsideHBorder(type, 4, 0, "BFBFBF");
        table.setInsideVBorder(type, 4, 0, "BFBFBF");
    }

    /** Word 的 run 里 \n 不换行，必须拆成多段文本并插 break */
    private static void writeText(XWPFRun run, String text) {
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (i > 0) {
                run.addBreak();
            }
            run.setText(lines[i], i);
        }
    }

    private static CellStyle headerStyle(XSSFWorkbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        return style;
    }

    /** 列宽按内容估算（中文算两格），不调 autoSizeColumn——它依赖 AWT 字体度量，服务端无头环境下又慢又可能抛错 */
    private static int displayWidth(String value) {
        int width = 0;
        for (int i = 0; i < value.length() && width < 60; i++) {
            width += value.charAt(i) > 0xFF ? 2 : 1;
        }
        return width;
    }

    private static boolean isNumeric(String value) {
        return !value.isEmpty() && NUMERIC.matcher(value).matches()
                && value.replace("-", "").replace(".", "").length() <= MAX_NUMERIC_DIGITS;
    }

    /** Excel 表名禁字符与 31 字上限，重名按大小写不敏感去重（Excel 自己就是这么判的） */
    private static String sheetName(String requested, int index, Set<String> used) {
        String name = requested.replaceAll("[\\\\/?*\\[\\]:]", "").replaceAll("^'+|'+$", "").trim();
        name = StringUtils.substring(name, 0, MAX_SHEET_NAME_CHARS);
        if (StringUtils.isBlank(name)) {
            name = "Sheet" + index;
        }
        String unique = name;
        int suffix = 2;
        while (!used.add(unique.toLowerCase(Locale.ROOT))) {
            String tail = "-" + suffix++;
            unique = StringUtils.substring(name, 0, MAX_SHEET_NAME_CHARS - tail.length()) + tail;
        }
        return unique;
    }
}