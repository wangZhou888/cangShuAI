package com.cangshu.ai.gateway.rag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextChunkerTest {

    @Test
    void chunk_shortTextSinglePiece() {
        assertEquals(List.of("短文本"), TextChunker.chunk("短文本", 500, 80));
    }

    @Test
    void chunk_emptyOrBlankReturnsEmpty() {
        assertTrue(TextChunker.chunk(null, 500, 80).isEmpty());
        assertTrue(TextChunker.chunk("   ", 500, 80).isEmpty());
    }

    @Test
    void chunk_longTextCoversContentWithOverlap() {
        String sentence = "这是一个用于测试分块行为的句子。";
        String text = sentence.repeat(100);
        List<String> chunks = TextChunker.chunk(text, 100, 20);
        assertTrue(chunks.size() > 1);
        // 每块不超目标长度，且优先在句界落刀
        for (String chunk : chunks) {
            assertTrue(chunk.length() <= 100);
        }
        assertTrue(chunks.get(0).endsWith("。"));
        // 相邻块有重叠（跨块语义不丢）
        String first = chunks.get(0);
        String second = chunks.get(1);
        String tail = first.substring(first.length() - 10);
        assertTrue(second.contains(tail));
    }

    @Test
    void chunk_noBoundaryHardCutStillTerminates() {
        String text = "a".repeat(1000);
        List<String> chunks = TextChunker.chunk(text, 100, 20);
        assertFalse(chunks.isEmpty());
        int total = chunks.stream().mapToInt(String::length).sum();
        assertTrue(total >= text.length());
    }
}
