package com.cangshu.ai.gateway.rag;

import com.cangshu.common.exception.ServiceException;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.apache.poi.xwpf.usermodel.IBodyElement;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 知识库文档文本提取：txt/md 按 UTF-8 直读，pdf 用 OpenPDF 逐页提取，
 * docx 用 POI 按段落输出（表格按行输出）。输出统一以换行分隔段落，交给 ParagraphChunker 分块。
 * 复用项目既有依赖（openpdf / poi-ooxml），不引入新解析库；扫描版 PDF 提取不到文本时明确报错。
 */
public final class DocumentTextExtractor {

    /** 上传扩展名白名单（小写） */
    public static final Set<String> SUPPORTED_EXTENSIONS = Set.of("txt", "md", "markdown", "pdf", "docx");

    private DocumentTextExtractor() {
    }

    public static String extract(String extension, byte[] bytes) {
        return switch (extension == null ? "" : extension) {
            case "txt", "md", "markdown" -> new String(bytes, StandardCharsets.UTF_8);
            case "pdf" -> pdf(bytes);
            case "docx" -> docx(bytes);
            default -> throw new ServiceException("不支持的文档格式：" + extension);
        };
    }

    private static String pdf(byte[] bytes) {
        String text;
        try {
            PdfReader reader = new PdfReader(bytes);
            try {
                PdfTextExtractor extractor = new PdfTextExtractor(reader);
                StringBuilder sb = new StringBuilder();
                for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                    String pageText = extractor.getTextFromPage(page);
                    if (pageText != null && !pageText.isBlank()) {
                        if (sb.length() > 0) {
                            sb.append("\n\n");
                        }
                        sb.append(pageText.trim());
                    }
                }
                text = sb.toString();
            } finally {
                reader.close();
            }
        } catch (IOException | RuntimeException e) {
            throw new ServiceException("PDF 解析失败，文件可能已加密或损坏");
        }
        if (text.isBlank()) {
            throw new ServiceException("PDF 未提取到文本（扫描件/图片型 PDF 暂不支持）");
        }
        return text;
    }

    private static String docx(byte[] bytes) {
        StringBuilder text = new StringBuilder();
        try (XWPFDocument document = new XWPFDocument(new ByteArrayInputStream(bytes))) {
            for (IBodyElement element : document.getBodyElements()) {
                if (element instanceof XWPFParagraph paragraph) {
                    appendLine(text, paragraph.getText());
                } else if (element instanceof XWPFTable table) {
                    for (XWPFTableRow row : table.getRows()) {
                        String line = row.getTableCells().stream()
                                .map(XWPFTableCell::getText)
                                .collect(Collectors.joining(" | "));
                        appendLine(text, line);
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            throw new ServiceException("Word 文档解析失败，请另存为 .docx 格式后重试");
        }
        return text.toString();
    }

    private static void appendLine(StringBuilder text, String line) {
        String trimmed = line == null ? "" : line.trim();
        if (trimmed.isEmpty()) {
            return;
        }
        if (text.length() > 0) {
            text.append('\n');
        }
        text.append(trimmed);
    }
}