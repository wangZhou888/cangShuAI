package com.cangshu.ai.gateway.rag;

import com.cangshu.common.exception.ServiceException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DocumentTextExtractorTest {

    @Test
    void extract_txtReadsUtf8() {
        String text = "中文内容\n\n第二段";
        assertEquals(text, DocumentTextExtractor.extract("txt", text.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void extract_mdAndMarkdownSameAsTxt() {
        byte[] bytes = "# 标题\n正文".getBytes(StandardCharsets.UTF_8);
        assertEquals("# 标题\n正文", DocumentTextExtractor.extract("md", bytes));
        assertEquals("# 标题\n正文", DocumentTextExtractor.extract("markdown", bytes));
    }

    @Test
    void extract_unsupportedExtensionThrows() {
        assertThrows(ServiceException.class, () -> DocumentTextExtractor.extract("exe", new byte[]{1}));
        assertThrows(ServiceException.class, () -> DocumentTextExtractor.extract(null, new byte[]{1}));
    }

    @Test
    void extract_brokenPdfThrowsServiceException() {
        assertThrows(ServiceException.class,
                () -> DocumentTextExtractor.extract("pdf", "不是PDF".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void extract_brokenDocxThrowsServiceException() {
        assertThrows(ServiceException.class,
                () -> DocumentTextExtractor.extract("docx", "不是DOCX".getBytes(StandardCharsets.UTF_8)));
    }
}