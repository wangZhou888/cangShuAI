package com.cangshu.ai.gateway.tool.util;

import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import tools.jackson.databind.JsonNode;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * 结构化内容 → PDF（OpenPDF 渲染），块结构与限额与 Word 共用 {@link DocumentBlocks}。
 * <p>
 * 中文字体两条路：默认用 PDF 的 CID 字体 STSong-Light（OpenPDF 自带 CMap，不内嵌字形，
 * 任何环境都能出文件，但阅读端要有中文字体才能显示，缺字体的机器会看到空白/方框）；
 * 配置 cangshu.ai.gateway.pdf.font-path 指向一个中文 TTF/TTC 后改为内嵌字形，
 * 文件变大几 MB，换来「在哪打开都长一样」。服务端不内置字体文件：Windows 的中文字体不可再分发。
 * <p>
 * 结构错误抛 {@link ServiceException}（中文、可操作），由工具转成 success:false 的 JSON 交回模型。
 */
public final class PdfFiles {

    private static final String CJK_FONT = "STSong-Light";
    private static final String CJK_ENCODING = "UniGB-UCS2-H";
    private static final float BODY_SIZE = 11f;
    private static final float PAGE_MARGIN = 56f;
    private static final Color BORDER = new Color(0xBF, 0xBF, 0xBF);
    private static final Color HEADER_BACKGROUND = new Color(0xF2, 0xF2, 0xF2);

    private PdfFiles() {
    }

    /** blocks 为 heading/paragraph/list/table 块数组；fontPath 为空时用非内嵌 CID 中文字体 */
    public static byte[] pdf(JsonNode blocks, String fontPath) {
        JsonNode items = DocumentBlocks.require(blocks);
        BaseFont baseFont = baseFont(fontPath);
        Font body = new Font(baseFont, BODY_SIZE);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, PAGE_MARGIN, PAGE_MARGIN, PAGE_MARGIN, PAGE_MARGIN);
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            int cells = 0;
            for (JsonNode block : items) {
                String type = DocumentBlocks.text(block.path("type"));
                cells += switch (type) {
                    case "heading" -> heading(document, block, baseFont);
                    case "paragraph" -> paragraph(document,
                            DocumentBlocks.requireText(block.path("text"), "paragraph"), body, 0);
                    case "list" -> list(document, block, body);
                    case "table" -> table(document, block, baseFont, body);
                    default -> throw new ServiceException(
                            "不支持的块类型【" + type + "】，可选 heading/paragraph/list/table");
                };
                if (cells > DocumentBlocks.MAX_CELLS) {
                    throw new ServiceException("文档内容超过上限（" + DocumentBlocks.MAX_CELLS
                            + " 个段落/单元格），请精简或拆分");
                }
            }
            // close 才会把正文与交叉引用表写进流，先关再取字节
            document.close();
            return out.toByteArray();
        } catch (DocumentException e) {
            throw new ServiceException("PDF 文件生成失败：" + DocumentBlocks.message(e));
        }
    }

    private static int heading(Document document, JsonNode block, BaseFont baseFont) throws DocumentException {
        int level = DocumentBlocks.level(block);
        Font font = new Font(baseFont, DocumentBlocks.HEADING_FONT_SIZE[level - 1], Font.BOLD);
        Paragraph paragraph = new Paragraph(DocumentBlocks.requireText(block.path("text"), "heading"), font);
        paragraph.setMultipliedLeading(1.3f);
        paragraph.setSpacingBefore(10);
        paragraph.setSpacingAfter(5);
        document.add(paragraph);
        return 1;
    }

    private static int paragraph(Document document, String text, Font font, float indent) throws DocumentException {
        Paragraph paragraph = new Paragraph(text, font);
        paragraph.setMultipliedLeading(1.45f);
        paragraph.setSpacingAfter(4);
        if (indent > 0) {
            paragraph.setIndentationLeft(indent);
        }
        document.add(paragraph);
        return 1;
    }

    /** 与 Word 一致：用「• / 1. 」前缀 + 左缩进，不依赖 PDF 的列表标记 */
    private static int list(Document document, JsonNode block, Font font) throws DocumentException {
        JsonNode items = DocumentBlocks.listItems(block);
        boolean ordered = block.path("ordered").asBoolean(false);
        int order = 1;
        for (JsonNode item : items) {
            paragraph(document, (ordered ? (order++) + ". " : "• ") + DocumentBlocks.text(item), font, 18);
        }
        return items.size();
    }

    private static int table(Document document, JsonNode block, BaseFont baseFont, Font body)
            throws DocumentException {
        JsonNode headers = block.path("headers");
        JsonNode rows = DocumentBlocks.tableRows(block);
        boolean hasHeader = headers.isArray() && !headers.isEmpty();
        int columns = DocumentBlocks.columnsOf(headers, rows, DocumentBlocks.MAX_TABLE_COLS, "表格");
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100);
        table.setSpacingBefore(6);
        table.setSpacingAfter(6);
        if (hasHeader) {
            // 跨页时表头自动重复，长表翻到第二页还知道每列是什么
            table.setHeaderRows(1);
            fillRow(table, headers, columns, new Font(baseFont, BODY_SIZE, Font.BOLD), true);
        }
        for (JsonNode row : rows) {
            fillRow(table, row, columns, body, false);
        }
        document.add(table);
        return (rows.size() + (hasHeader ? 1 : 0)) * columns;
    }

    private static void fillRow(PdfPTable table, JsonNode values, int columns, Font font, boolean header) {
        for (int c = 0; c < columns; c++) {
            PdfPCell cell = new PdfPCell(new Phrase(c < values.size() ? DocumentBlocks.text(values.get(c)) : "", font));
            cell.setBorderColor(BORDER);
            cell.setBorderWidth(0.5f);
            cell.setPadding(4);
            if (header) {
                cell.setBackgroundColor(HEADER_BACKGROUND);
            }
            table.addCell(cell);
        }
    }

    private static BaseFont baseFont(String fontPath) {
        boolean embedded = StringUtils.isNotBlank(fontPath);
        try {
            if (embedded) {
                String path = fontPath.trim();
                // TTC 是字体集合，OpenPDF 要求「路径,面序号」，不给会直接报字体无效
                if (path.toLowerCase(Locale.ROOT).endsWith(".ttc")) {
                    path += ",0";
                }
                return BaseFont.createFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
            }
            return BaseFont.createFont(CJK_FONT, CJK_ENCODING, BaseFont.NOT_EMBEDDED);
        } catch (DocumentException | IOException e) {
            throw new ServiceException(embedded
                    ? "PDF 字体加载失败【" + fontPath + "】：请确认 font-path 指向服务端可读的中文 TTF/TTC 文件（"
                            + DocumentBlocks.message(e) + "）"
                    : "PDF 中文字体初始化失败：" + DocumentBlocks.message(e));
        }
    }
}