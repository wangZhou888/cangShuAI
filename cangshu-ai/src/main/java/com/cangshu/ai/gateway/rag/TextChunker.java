package com.cangshu.ai.gateway.rag;

import java.util.ArrayList;
import java.util.List;

/**
 * 文本分块：按目标长度滑窗切分，优先在句界/段落边界落刀，相邻块保留重叠。
 * 纯字符级切分（不依赖分词器），对中英文混排都够用；块质量直接影响检索命中率。
 */
public final class TextChunker {

    /** 落刀边界候选：段落优先，其次中英文句末标点 */
    private static final String BOUNDARIES = "\n。！？；.!?;";

    private TextChunker() {
    }

    /**
     * @param text    原文
     * @param size    目标块长度（字符）
     * @param overlap 相邻块重叠长度（字符，须小于 size）
     */
    public static List<String> chunk(String text, int size, int overlap) {
        List<String> chunks = new ArrayList<>();
        if (text == null || text.isBlank() || size <= 0) {
            return chunks;
        }
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n').trim();
        int step = Math.max(1, size - Math.max(0, Math.min(overlap, size - 1)));
        int start = 0;
        while (start < normalized.length()) {
            int end = Math.min(start + size, normalized.length());
            if (end < normalized.length()) {
                // 在后半段内找最靠后的边界落刀，避免把句子拦腰切断；找不到就硬切
                int boundary = lastBoundary(normalized, start + size / 2, end);
                if (boundary > start) {
                    end = boundary;
                }
            }
            String piece = normalized.substring(start, end).trim();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= normalized.length()) {
                break;
            }
            start = Math.max(end - Math.max(0, Math.min(overlap, size - 1)), start + step);
        }
        return chunks;
    }

    /** 在 [from, to) 内从后往前找边界字符，返回边界后一位；无边界返回 -1 */
    private static int lastBoundary(String text, int from, int to) {
        for (int i = to - 1; i >= from; i--) {
            if (BOUNDARIES.indexOf(text.charAt(i)) >= 0) {
                return i + 1;
            }
        }
        return -1;
    }
}
