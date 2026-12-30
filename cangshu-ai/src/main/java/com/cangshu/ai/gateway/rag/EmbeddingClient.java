package com.cangshu.ai.gateway.rag;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.ai.domain.AiModel;
import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.enums.AiModelType;
import com.cangshu.ai.enums.AiStatus;
import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.route.ApiKeyRouter;
import com.cangshu.ai.gateway.route.KeyCircuitBreaker;
import com.cangshu.ai.service.AiApiKeyService;
import com.cangshu.ai.service.AiModelService;
import com.cangshu.ai.service.AiVendorService;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.bgesmallzhv15.BgeSmallZhV15EmbeddingModel;
import dev.langchain4j.model.openai.OpenAiEmbeddingModel;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 向量化客户端：优先复用网关的模型/厂商/密钥体系调用远程 embedding 模型（OpenAI 兼容协议），
 * 密钥路由、熔断与故障转移约定与对话链路一致；客户端按 地址+密钥+模型 指纹缓存复用。
 * 未配置 embedding-model-id 时回退到 LangChain4j 内置本地模型（bge-small-zh-v1.5，进程内 ONNX，离线可用）。
 * 远程调用失败抛业务异常：入库场景透出给用户，检索场景由 SkillRagService 捕获后降级。
 * 注意：入库与检索须用同一向量空间；切换远程/本地模型后，旧向量维度不一致会被余弦判 0（不报错，仅无命中）。
 */
@Slf4j
@Component
public class EmbeddingClient {

    private final Map<String, OpenAiEmbeddingModel> clientCache = new ConcurrentHashMap<>();

    /** 内置本地向量模型（懒加载单例，首次使用时初始化 ONNX 会话） */
    private volatile EmbeddingModel localEmbeddingModel;

    @Resource
    private AiModelService aiModelService;
    @Resource
    private AiVendorService aiVendorService;
    @Resource
    private AiApiKeyService aiApiKeyService;
    @Resource
    private ApiKeyRouter apiKeyRouter;
    @Resource
    private KeyCircuitBreaker circuitBreaker;
    @Resource
    private AiGatewayProperties gatewayProperties;

    /**
     * 批量向量化（内部按 embedBatchSize 分批请求）。
     *
     * @param userId 密钥路由归属用户
     * @param texts  待向量化文本（空列表直接返回空结果）
     */
    public List<float[]> embed(Long userId, List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return List.of();
        }
        AiGatewayProperties.Rag rag = gatewayProperties.getRag();
        if (rag.getEmbeddingModelId() == null) {
            return embedLocal(texts);
        }
        AiModel model = aiModelService.selectAiModelById(rag.getEmbeddingModelId());
        if (model == null || !AiStatus.ENABLED.matches(model.getStatus())) {
            throw new ServiceException("向量化模型不存在或已停用");
        }
        if (!AiModelType.EMBEDDING.getCode().equalsIgnoreCase(model.getModelType())) {
            throw new ServiceException("配置的向量化模型不是 embedding 类型");
        }
        AiVendor vendor = aiVendorService.selectAiVendorById(model.getVendorId());
        if (vendor == null || !AiStatus.ENABLED.matches(vendor.getStatus())) {
            throw new ServiceException("向量化模型归属厂商不存在或已停用");
        }

        List<AiApiKey> candidateKeys = apiKeyRouter.selectOrder(userId, vendor.getId(), model.getId(),
                Math.max(1, gatewayProperties.getMaxFailover()));
        RuntimeException lastError = null;
        for (AiApiKey key : candidateKeys) {
            final String plainKey;
            try {
                plainKey = aiApiKeyService.selectPlainKeyValue(key.getId());
            } catch (RuntimeException e) {
                log.warn("[AI-RAG] 密钥解密失败已跳过 keyId={}, error={}", key.getId(), e.getMessage());
                continue;
            }
            try {
                OpenAiEmbeddingModel client = clientCache.computeIfAbsent(
                        cacheKey(vendor.getBaseUrl(), plainKey, model.getModelCode()),
                        k -> OpenAiEmbeddingModel.builder()
                                .baseUrl(vendor.getBaseUrl())
                                .apiKey(plainKey)
                                .modelName(model.getModelCode())
                                .timeout(Duration.ofSeconds(rag.getTimeoutSeconds()))
                                .build());
                List<float[]> vectors = new ArrayList<>(texts.size());
                int batch = Math.max(1, rag.getEmbedBatchSize());
                for (int i = 0; i < texts.size(); i += batch) {
                    List<String> part = texts.subList(i, Math.min(i + batch, texts.size()));
                    List<TextSegment> segments = part.stream().map(TextSegment::from).toList();
                    for (Embedding embedding : client.embedAll(segments).content()) {
                        vectors.add(embedding.vector());
                    }
                }
                circuitBreaker.recordSuccess(key.getId());
                return vectors;
            } catch (RuntimeException e) {
                circuitBreaker.recordFailure(key.getId(), key.getFailThreshold(), key.getFailTimeout());
                lastError = e;
                log.warn("[AI-RAG] 向量化调用失败 keyId={}, 剩余候选={}, error={}",
                        key.getId(), candidateKeys.size() - candidateKeys.indexOf(key) - 1, e.getMessage());
            }
        }
        log.error("[AI-RAG] 向量化调用失败（候选密钥全部耗尽） model={}", model.getModelCode(), lastError);
        throw new ServiceException("向量化模型调用失败，请稍后重试");
    }

    /** 内置本地向量化：进程内 ONNX 模型，无需密钥/网络；失败抛业务异常由上层降级 */
    private List<float[]> embedLocal(List<String> texts) {
        try {
            EmbeddingModel model = localModel();
            List<TextSegment> segments = texts.stream().map(TextSegment::from).toList();
            List<float[]> vectors = new ArrayList<>(texts.size());
            for (Embedding embedding : model.embedAll(segments).content()) {
                vectors.add(embedding.vector());
            }
            return vectors;
        } catch (RuntimeException e) {
            log.error("[AI-RAG] 内置本地向量化失败 texts={}", texts.size(), e);
            throw new ServiceException("本地向量化失败，请稍后重试");
        }
    }

    /** 懒加载内置本地模型单例（双重检查锁，ONNX 会话线程安全可共享） */
    private EmbeddingModel localModel() {
        EmbeddingModel model = localEmbeddingModel;
        if (model == null) {
            synchronized (this) {
                model = localEmbeddingModel;
                if (model == null) {
                    model = new BgeSmallZhV15EmbeddingModel();
                    localEmbeddingModel = model;
                    log.info("[AI-RAG] 已启用内置本地向量模型 bge-small-zh-v1.5（未配置远程 embedding-model-id）");
                }
            }
        }
        return model;
    }

    /** 客户端缓存指纹：哈希 地址+密钥+模型，明文密钥不落缓存键（与 ClientCacheKeys 同约定） */
    private static String cacheKey(String baseUrl, String apiKey, String modelCode) {
        String raw = String.join("\u0001", StringUtils.defaultString(baseUrl),
                StringUtils.defaultString(apiKey), StringUtils.defaultString(modelCode));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
