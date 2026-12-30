package com.cangshu.ai.gateway.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * 段落优先分块：按空行切段（无空行的文本退化为按单换行切段），
 * 相邻短段落合并到目标长度以内，超长单段落退化为 TextChunker 的句界滑窗。
 * 段落边界即语义边界，比纯滑窗切出的检索片段更完整。
 */
public final class ParagraphChunker {

    private ParagraphChunker() {
    }

    /**
     * @param text    原文
     * @param size    目标块长度（字符）
     * @param overlap 超长段落滑窗切分时的相邻块重叠长度（须小于 size）
     */
    public static List<String> chunk(String text, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank() || size <= 0) {
            return chunks;
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim();
        String[] parts = normalized.split("\n[ \t]*\n");
        if (parts.length <= 1 && normalized.indexOf('\n') >= 0) {
            parts = normalized.split("\n");
        }
        StringBuilder buffer = new StringBuilder();
        for (String part : parts) {
            String paragraph = part.trim();
            if (paragraph.isEmpty()) {
                continue;
            }
            if (paragraph.length() > size) {
                flush(buffer, chunks);
                chunks.addAll(TextChunker.chunk(paragraph, size, overlap));
                continue;
            }
            if (buffer.length() > 0 && buffer.length() + 1 + paragraph.length() > size) {
                flush(buffer, chunks);
            }
            if (buffer.length() > 0) {
                buffer.append('\n');
            }
            buffer.append(paragraph);
        }
        flush(buffer, chunks);
        return chunks;
    }

    private static void flush(StringBuilder buffer, List<String> chunks) {
        if (buffer.length() > 0) {
            chunks.add(buffer.toString());
            buffer.setLength(0);
        }
    }
}