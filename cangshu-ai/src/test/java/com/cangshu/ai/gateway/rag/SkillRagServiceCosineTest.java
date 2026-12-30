package com.cangshu.ai.gateway.rag;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkillRagServiceCosineTest {

    @Test
    void cosine_identicalVectorsIsOne() {
        float[] v = {1f, 2f, 3f};
        assertEquals(1.0, SkillRagService.cosine(v, v), 1e-9);
    }

    @Test
    void cosine_orthogonalVectorsIsZero() {
        assertEquals(0.0, SkillRagService.cosine(new float[]{1f, 0f}, new float[]{0f, 1f}), 1e-9);
    }

    @Test
    void cosine_oppositeVectorsIsMinusOne() {
        assertEquals(-1.0, SkillRagService.cosine(new float[]{1f, 2f}, new float[]{-1f, -2f}), 1e-9);
    }

    @Test
    void cosine_zeroOrMismatchedVectorsIsZero() {
        assertEquals(0.0, SkillRagService.cosine(new float[]{0f, 0f}, new float[]{1f, 1f}));
        assertEquals(0.0, SkillRagService.cosine(new float[]{1f}, new float[]{1f, 2f}));
        assertEquals(0.0, SkillRagService.cosine(null, new float[]{1f}));
    }
}
