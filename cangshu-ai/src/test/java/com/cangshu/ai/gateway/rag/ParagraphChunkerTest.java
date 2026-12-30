package com.cangshu.ai.gateway.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParagraphChunkerTest {

    @Test
    void chunk_emptyOrBlankReturnsEmpty() {
        assertTrue(ParagraphChunker.chunk(null, 500, 80).isEmpty());
        assertTrue(ParagraphChunker.chunk("   ", 500, 80).isEmpty());
    }

    @Test
    void chunk_shortTextSinglePiece() {
        assertEquals(List.of("短文本"), ParagraphChunker.chunk("短文本", 500, 80));
    }

    @Test
    void chunk_blankLineParagraphsMergeWithinSize() {
        List<String> chunks = ParagraphChunker.chunk("第一段\n\n第二段\n\n第三段", 500, 80);
        assertEquals(1, chunks.size());
        assertEquals("第一段\n第二段\n第三段", chunks.get(0));
    }

    @Test
    void chunk_paragraphsFlushWhenExceedingSize() {
        List<String> chunks = ParagraphChunker.chunk("aaaaaa\n\nbbbbbb\n\ncccccc", 10, 2);
        assertEquals(3, chunks.size());
        assertEquals("aaaaaa", chunks.get(0));
        assertEquals("bbbbbb", chunks.get(1));
        assertEquals("cccccc", chunks.get(2));
    }

    @Test
    void chunk_lineBasedTextWithoutBlankLines() {
        List<String> chunks = ParagraphChunker.chunk("第一行\n第二行\n第三行", 500, 80);
        assertEquals(1, chunks.size());
        assertTrue(chunks.get(0).contains("第一行"));
        assertTrue(chunks.get(0).contains("第三行"));
    }

    @Test
    void chunk_longParagraphFallsBackToSentenceWindow() {
        String sentence = "这是一个用于测试超长段落切分的句子。";
        List<String> chunks = ParagraphChunker.chunk(sentence.repeat(50), 50, 10);
        assertTrue(chunks.size() > 1);
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 50);
        }
    }

    @Test
    void chunk_mixedShortAndLongParagraphsKeepsOrder() {
        String longParagraph = "无边界长段落".repeat(30);
        List<String> chunks = ParagraphChunker.chunk("开头段\n\n" + longParagraph + "\n\n结尾段", 40, 5);
        assertEquals("开头段", chunks.get(0));
        assertEquals("结尾段", chunks.get(chunks.size() - 1));
        assertTrue(chunks.size() > 2);
    }
}