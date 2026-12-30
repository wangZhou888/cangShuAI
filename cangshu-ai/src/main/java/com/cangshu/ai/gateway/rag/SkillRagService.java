package com.cangshu.ai.gateway.rag;

import com.cangshu.ai.domain.AiSkill;
import com.cangshu.ai.domain.AiSkillChunk;
import com.cangshu.ai.domain.AiSkillDocument;
import com.cangshu.ai.domain.table.AiSkillChunkTableDef;
import com.cangshu.ai.domain.table.AiSkillDocumentTableDef;
import com.cangshu.ai.domain.table.AiSkillTableDef;
import com.cangshu.ai.enums.AiSkillType;
import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.tool.service.AiFileStore;
import com.cangshu.ai.mapper.AiSkillChunkMapper;
import com.cangshu.ai.mapper.AiSkillDocumentMapper;
import com.cangshu.ai.mapper.AiSkillMapper;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.JsonUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * RAG 知识库服务：文档入库（分块+向量化+落 MySQL）与对话检索（内存余弦 top-k）。
 *
 * 存储与检索约定：
 * - 两表存储：ai_skill_document 存文档名称与原件落盘地址（/profile/... 可下载），
 *   ai_skill_chunk 存分块明文与向量（JSON 数组），不引入额外向量基础设施；
 * - 支持 txt/md/pdf/docx，提取文本后按段落优先分块（ParagraphChunker）；
 * - 检索按技能整体加载进 LRU 内存缓存（上限 rag.cacheMaxSkills 个技能），
 *   单技能分块数受 rag.maxChunksPerSkill 配额约束，堆占用可控；
 * - 入库/删文档/删技能即时失效缓存，下一轮检索自动重建；
 * - 检索链路任何失败（未配置模型、调用失败、脏向量）都降级为「无检索上下文」，对话不中断。
 *
 * 归属隔离：所有读写强制 user_id=技能属主，与技能本体同一套隔离底座。
 */
@Slf4j
@Service
public class SkillRagService {

    @Resource
    private AiSkillMapper aiSkillMapper;
    @Resource
    private AiSkillDocumentMapper aiSkillDocumentMapper;
    @Resource
    private AiSkillChunkMapper aiSkillChunkMapper;
    @Resource
    private EmbeddingClient embeddingClient;
    @Resource
    private AiFileStore aiFileStore;
    @Resource
    private AiGatewayProperties gatewayProperties;

    /** 技能向量缓存（LRU）：访问序 LinkedHashMap，超出配额淘汰最久未用技能 */
    private final Map<Long, List<ChunkVector>> vectorCache = Collections.synchronizedMap(
            new LinkedHashMap<>(16, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<Long, List<ChunkVector>> eldest) {
                    return size() > Math.max(1, gatewayProperties.getRag().getCacheMaxSkills());
                }
            });

    /**
     * 文档入库：校验归属与配额 → 提取文本 → 段落分块 → 批量向量化 → 原件落盘 → 落库 → 失效缓存。
     * 向量化在落库前完成，失败不留半截数据；落库失败补偿清除已写入的文档、分块与原件文件。
     *
     * @param filename 上传原始文件名（含扩展名，决定解析方式与文档名称）
     * @param bytes    原件字节
     * @return 入库后的文档（含分块数与原件地址）
     */
    public AiSkillDocument ingestDocument(Long skillId, String filename, byte[] bytes) {
        Long userId = SecurityUtils.getUserId();
        AiSkill skill = requireOwnedSkill(skillId, userId);
        if (!AiSkillType.RAG.matches(skill.getSkillType())) {
            throw new ServiceException("技能【" + skill.getSkillName() + "】不是知识库(RAG)类型，无法上传文档");
        }
        AiGatewayProperties.Rag rag = gatewayProperties.getRag();
        String extension = AiFileStore.extension(filename);
        if (!DocumentTextExtractor.SUPPORTED_EXTENSIONS.contains(extension)) {
            throw new ServiceException("仅支持 txt / md / pdf / docx 文档");
        }
        if (bytes == null || bytes.length == 0) {
            throw new ServiceException("上传文件为空");
        }
        String fullName = AiFileStore.lastSegment(filename);
        String name = StringUtils.trim(fullName.substring(0, fullName.length() - extension.length() - 1));
        if (StringUtils.isBlank(name) || name.length() > 128) {
            throw new ServiceException("文档名称须为1~128个字符");
        }
        String text = DocumentTextExtractor.extract(extension, bytes);
        if (StringUtils.isBlank(text)) {
            throw new ServiceException("文档内容为空");
        }
        if (text.length() > rag.getMaxDocChars()) {
            throw new ServiceException("文档超过" + rag.getMaxDocChars() + "字符上限，请拆分后上传");
        }
        checkDocNameUnique(skillId, name);
        checkQuota(skillId, rag);

        List<String> pieces = ParagraphChunker.chunk(text, rag.getChunkSize(), rag.getChunkOverlap());
        if (pieces.isEmpty()) {
            throw new ServiceException("文档内容为空");
        }
        long existingChunks = countChunks(skillId);
        if (existingChunks + pieces.size() > rag.getMaxChunksPerSkill()) {
            throw new ServiceException("知识库分块总数将超过上限（" + rag.getMaxChunksPerSkill()
                    + "），请先删除部分文档或精简内容");
        }

        List<float[]> vectors = embeddingClient.embed(userId, pieces);
        if (vectors.size() != pieces.size()) {
            throw new ServiceException("向量化结果数量异常，请重试");
        }

        AiFileStore.Stored stored;
        try {
            stored = aiFileStore.save(name, extension, bytes);
        } catch (IOException e) {
            log.error("[AI-RAG] 文档原件落盘失败 skillId={}, docName={}", skillId, name, e);
            throw new ServiceException("文档文件保存失败，请重试");
        }

        AiSkillDocument document = new AiSkillDocument();
        document.setSkillId(skillId);
        document.setUserId(userId);
        document.setDocName(name);
        document.setFilePath(stored.filePath());
        document.setFileType(extension);
        document.setFileSize(stored.sizeBytes());
        document.setChunkCount(pieces.size());
        document.setCharCount(text.length());
        AuditUtils.fillCreate(document);
        try {
            aiSkillDocumentMapper.insertSelective(document);
            List<AiSkillChunk> chunks = new ArrayList<>(pieces.size());
            for (int i = 0; i < pieces.size(); i++) {
                AiSkillChunk chunk = new AiSkillChunk();
                chunk.setDocId(document.getId());
                chunk.setSkillId(skillId);
                chunk.setUserId(userId);
                chunk.setChunkIndex(i);
                chunk.setContent(pieces.get(i));
                chunk.setEmbedding(JsonUtils.toJsonString(vectors.get(i)));
                chunk.setCreateTime(LocalDateTime.now());
                chunks.add(chunk);
            }
            aiSkillChunkMapper.insertBatch(chunks);
        } catch (RuntimeException e) {
            // 补偿：文档行已写入但分块失败时清掉残档与原件，避免列表里出现空文档
            if (document.getId() != null) {
                deleteChunksByDoc(document.getId());
                aiSkillDocumentMapper.deleteById(document.getId());
            }
            aiFileStore.delete(stored.filePath());
            log.error("[AI-RAG] 文档入库失败 skillId={}, docName={}", skillId, name, e);
            throw new ServiceException("知识库文档保存失败，请重试");
        }
        invalidate(skillId);
        log.info("[AI-RAG] 文档入库成功 userId={}, skillId={}, docName={}, 类型={}, 分块={}",
                userId, skillId, name, extension, pieces.size());
        return document;
    }

    /** 本人技能的文档列表 */
    public List<AiSkillDocument> listDocuments(Long skillId) {
        Long userId = SecurityUtils.getUserId();
        requireOwnedSkill(skillId, userId);
        AiSkillDocumentTableDef table = AiSkillDocumentTableDef.AI_SKILL_DOCUMENT;
        return aiSkillDocumentMapper.selectListByQuery(QueryWrapper.create()
                .where(table.SKILL_ID.eq(skillId))
                .and(table.USER_ID.eq(userId))
                .orderBy(table.ID, false));
    }

    /** 删除本人技能的文档（连带分块与原件文件），失效缓存 */
    public void deleteDocument(Long skillId, Long docId) {
        Long userId = SecurityUtils.getUserId();
        requireOwnedSkill(skillId, userId);
        AiSkillDocumentTableDef table = AiSkillDocumentTableDef.AI_SKILL_DOCUMENT;
        AiSkillDocument document = aiSkillDocumentMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(docId))
                .and(table.SKILL_ID.eq(skillId))
                .and(table.USER_ID.eq(userId)));
        if (document == null) {
            throw new ServiceException("文档不存在或无权操作");
        }
        deleteChunksByDoc(docId);
        aiSkillDocumentMapper.deleteById(docId);
        deleteOriginalFile(document.getFilePath(), docId);
        invalidate(skillId);
    }

    /** 技能删除时连带清除知识库（由技能服务在归属过滤后调用） */
    public void purgeSkills(List<Long> skillIds, Long userId) {
        if (skillIds == null || skillIds.isEmpty()) {
            return;
        }
        AiSkillDocumentTableDef docTable = AiSkillDocumentTableDef.AI_SKILL_DOCUMENT;
        List<AiSkillDocument> documents = aiSkillDocumentMapper.selectListByQuery(QueryWrapper.create()
                .where(docTable.USER_ID.eq(userId))
                .and(docTable.SKILL_ID.in(skillIds)));
        AiSkillChunkTableDef chunkTable = AiSkillChunkTableDef.AI_SKILL_CHUNK;
        aiSkillChunkMapper.deleteByQuery(QueryWrapper.create()
                .where(chunkTable.USER_ID.eq(userId))
                .and(chunkTable.SKILL_ID.in(skillIds)));
        aiSkillDocumentMapper.deleteByQuery(QueryWrapper.create()
                .where(docTable.USER_ID.eq(userId))
                .and(docTable.SKILL_ID.in(skillIds)));
        for (AiSkillDocument document : documents) {
            deleteOriginalFile(document.getFilePath(), document.getId());
        }
        skillIds.forEach(this::invalidate);
    }

    /** 原件删除失败只告警不回滚：库记录已清，残留文件不影响业务，留日志供人工清理 */
    private void deleteOriginalFile(String filePath, Long docId) {
        if (StringUtils.isNotBlank(filePath) && !aiFileStore.delete(filePath)) {
            log.warn("[AI-RAG] 文档原件删除失败（可能已被手工清理） docId={}, path={}", docId, filePath);
        }
    }

    /**
     * 对话检索：取技能知识库中与本轮提问最相关的 top-k 分块原文。
     * 全程降级友好：未启用/无文档/调用失败一律返回空列表，绝不让检索拖垮对话。
     * 未配置远程向量模型时由 EmbeddingClient 回退内置本地模型，检索照常进行。
     */
    public List<String> retrieve(AiSkill skill, String query) {
        AiGatewayProperties.Rag rag = gatewayProperties.getRag();
        if (!rag.isEnabled() || skill == null || StringUtils.isBlank(query)) {
            return List.of();
        }
        try {
            List<ChunkVector> vectors = loadVectors(skill.getId(), skill.getUserId());
            if (vectors.isEmpty()) {
                return List.of();
            }
            float[] queryVector = embeddingClient.embed(skill.getUserId(), List.of(query)).get(0);
            record Scored(String content, double score) {
            }
            List<Scored> scored = new ArrayList<>();
            for (ChunkVector vector : vectors) {
                double score = cosine(queryVector, vector.vector());
                if (score >= rag.getMinScore()) {
                    scored.add(new Scored(vector.content(), score));
                }
            }
            scored.sort(Comparator.comparingDouble(Scored::score).reversed());
            List<String> top = scored.stream().limit(Math.max(1, rag.getTopK()))
                    .map(Scored::content).toList();
            log.info("[AI-RAG] 检索完成 skillId={}, 候选分块={}, 命中={}", skill.getId(), vectors.size(), top.size());
            return top;
        } catch (RuntimeException e) {
            log.warn("[AI-RAG] 检索失败已降级为纯提示词技能 skillId={}, error={}", skill.getId(), e.getMessage());
            return List.of();
        }
    }

    /** 失效技能向量缓存（入库/删文档/删技能后调用） */
    public void invalidate(Long skillId) {
        if (skillId != null) {
            vectorCache.remove(skillId);
        }
    }

    private List<ChunkVector> loadVectors(Long skillId, Long userId) {
        List<ChunkVector> cached = vectorCache.get(skillId);
        if (cached != null) {
            return cached;
        }
        AiSkillChunkTableDef table = AiSkillChunkTableDef.AI_SKILL_CHUNK;
        List<AiSkillChunk> rows = aiSkillChunkMapper.selectListByQuery(QueryWrapper.create()
                .where(table.SKILL_ID.eq(skillId))
                .and(table.USER_ID.eq(userId))
                .orderBy(table.CHUNK_INDEX, true));
        List<ChunkVector> vectors = new ArrayList<>(rows.size());
        for (AiSkillChunk row : rows) {
            try {
                float[] vector = JsonUtils.parseObject(row.getEmbedding(), float[].class);
                if (vector != null && vector.length > 0 && StringUtils.isNotBlank(row.getContent())) {
                    vectors.add(new ChunkVector(row.getContent(), vector));
                }
            } catch (RuntimeException e) {
                // 坏向量行跳过：检索不该因一列脏数据整体失败
                log.warn("[AI-RAG] 分块向量解析失败已跳过 chunkId={}", row.getId());
            }
        }
        vectorCache.put(skillId, vectors);
        return vectors;
    }

    /** 余弦相似度（零向量返回0，维度不一致返回0） */
    static double cosine(float[] a, float[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) {
            return 0;
        }
        double dot = 0;
        double normA = 0;
        double normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    private AiSkill requireOwnedSkill(Long skillId, Long userId) {
        if (skillId == null) {
            throw new ServiceException("技能不存在或无权操作");
        }
        AiSkillTableDef table = AiSkillTableDef.AI_SKILL;
        AiSkill skill = aiSkillMapper.selectOneByQuery(QueryWrapper.create()
                .where(table.ID.eq(skillId))
                .and(table.USER_ID.eq(userId)));
        if (skill == null) {
            throw new ServiceException("技能不存在或无权操作");
        }
        return skill;
    }

    private void checkDocNameUnique(Long skillId, String docName) {
        AiSkillDocumentTableDef table = AiSkillDocumentTableDef.AI_SKILL_DOCUMENT;
        long count = aiSkillDocumentMapper.selectCountByQuery(QueryWrapper.create()
                .where(table.SKILL_ID.eq(skillId))
                .and(table.DOC_NAME.eq(docName)));
        if (count > 0) {
            throw new ServiceException("文档【" + docName + "】已存在，请先删除再重新上传");
        }
    }

    private void checkQuota(Long skillId, AiGatewayProperties.Rag rag) {
        AiSkillDocumentTableDef table = AiSkillDocumentTableDef.AI_SKILL_DOCUMENT;
        long docs = aiSkillDocumentMapper.selectCountByQuery(QueryWrapper.create()
                .where(table.SKILL_ID.eq(skillId)));
        if (docs >= rag.getMaxDocsPerSkill()) {
            throw new ServiceException("文档数量已达上限（" + rag.getMaxDocsPerSkill() + "个）");
        }
    }

    private long countChunks(Long skillId) {
        AiSkillChunkTableDef table = AiSkillChunkTableDef.AI_SKILL_CHUNK;
        return aiSkillChunkMapper.selectCountByQuery(QueryWrapper.create()
                .where(table.SKILL_ID.eq(skillId)));
    }

    private void deleteChunksByDoc(Long docId) {
        AiSkillChunkTableDef table = AiSkillChunkTableDef.AI_SKILL_CHUNK;
        aiSkillChunkMapper.deleteByQuery(QueryWrapper.create().where(table.DOC_ID.eq(docId)));
    }

    /** 内存检索单元：分块原文 + 向量 */
    private record ChunkVector(String content, float[] vector) {
    }
}
