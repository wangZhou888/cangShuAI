package com.cangshu.ai.gateway.config;

import com.cangshu.ai.enums.GatewayEngine;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * AI 网关配置（cangshu.ai.gateway.*）。
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "cangshu.ai.gateway")
public class AiGatewayProperties {

    /** 默认调用引擎：langchain4j（请求显式指定 engine 时优先取请求值） */
    private String engine = GatewayEngine.LANGCHAIN4J.getName();

    /** 单次请求最多尝试的密钥个数（主选 + 故障转移备援） */
    private int maxFailover = 3;

    /** 同步调用超时秒数 */
    private int timeoutSeconds = 120;

    /**
     * 流式单次模型往返超时秒数。
     * <p>
     * 底层 JDK HttpClient 的 readTimeout 是「整个响应体」的一次性硬上限（Spring
     * JdkClientHttpRequest 在发请求时就排定关闭时刻，不会随增量续期），所以它切的是
     * 一次模型往返的总时长，而不是「多久没数据」。长回答、以及工具循环里每轮的正文生成
     * 都要在这一点内完成，过短会把正在正常输出的回答腰斩。
     */
    private int streamTimeoutSeconds = 600;

    /**
     * 流式截断自动续写的厂商白名单（ai_vendor.vendor_code，忽略大小写）。
     * 本地部署模型按算力而非 token 计费，误判多续一轮也零成本；第三方 API 按 token 计费，
     * 不在名单内绝不自动补请求——检测到截断只在 done 上打标、由用户自行回复「继续」。
     */
    private List<String> autoContinueVendors = List.of("ollama");

    /** 会话记忆配置（cangshu.ai.gateway.memory.*） */
    private Memory memory = new Memory();

    /** agent 工具配置（cangshu.ai.gateway.tools.*） */
    private Tools tools = new Tools();

    /** 图片输入（视觉）配置（cangshu.ai.gateway.vision.*） */
    private Vision vision = new Vision();

    /** RAG 知识库技能配置（cangshu.ai.gateway.rag.*） */
    private Rag rag = new Rag();

    /**
     * 图片输入：请求可随文本携带本系统上传的图片地址，网关读盘转 base64 后与文字一起发给多模态模型。
     * 图片按 base64 进入消息，每轮都会重发给模型并计入输入 token，所以上限从紧。
     */
    @Getter
    @Setter
    public static class Vision {

        /** 是否允许请求携带图片（关闭后带图请求直接拒绝，纯文本对话不受影响） */
        private boolean enabled = true;

        /** 单次请求最多携带的图片张数 */
        private int maxImages = 4;

        /** 单张图片大小上限（MB） */
        private int maxImageMb = 8;

        /** 单次请求图片总量上限（MB） */
        private int maxTotalMb = 16;
    }

    /**
     * agent 工具调用（网页搜索、页面读取、文档生成等）：
     * 开启后网关随每次对话请求下发已注册工具，模型按需调用并把结果交回大模型生成最终回答。
     */
    @Getter
    @Setter
    public static class Tools {

        /** 是否随请求下发 agent 工具（关闭后网关回退为纯对话） */
        private boolean enabled = true;

        /** 工具调用循环的最大轮次（模型连续要求调用工具的上限） */
        private int maxIterations = 12;

        /**
         * 允许的空转重复次数（同一工具 + 同一入参重复请求，直接回上次结果不再打外部接口）。
         * 超出后停止下发工具，让模型基于已有结果作答，避免它换个空格继续绕圈。
         */
        private int maxRepeatCalls = 2;

        /** 连续失败的工具调用次数上限（任一成功即清零），超出后同样停止调用工具并收口 */
        private int maxConsecutiveFailures = 3;
    }

    /**
     * 多轮对话工作记忆：Redis 滑动窗口 + DB 全量历史。
     */
    @Getter
    @Setter
    public static class Memory {

        /** 是否启用会话记忆（关闭后网关回退为单轮无上下文） */
        private boolean enabled = true;

        /** 每次请求携带的历史消息条数上限（滑动窗口，约等于 N/2 轮对话） */
        private int windowSize = 20;

        /** Redis 工作记忆过期分钟数（过期后自动从 DB 重建窗口） */
        private int ttlMinutes = 30;
    }

    /**
     * RAG 知识库技能：向量存 MySQL（JSON 数组），检索时按技能加载进内存做余弦相似度。
     * embeddingModelId 未配置时回退内置本地模型 bge-small-zh-v1.5；远程调用失败时降级为纯提示词，对话不中断。
     */
    @Getter
    @Setter
    public static class Rag {

        /** 是否启用 rag 检索（关闭后 rag 技能按纯提示词生效） */
        private boolean enabled = true;

        /** 向量化使用的模型ID（ai_model.id，须为 embedding 类型；留空则用内置本地向量模型） */
        private Long embeddingModelId;

        /** 每轮检索注入的相关分块数上限 */
        private int topK = 4;

        /** 余弦相似度下限（低于此值的分块视为不相关，不注入） */
        private double minScore = 0.25;

        /** 分块目标长度（字符数，段落优先合并到此长度） */
        private int chunkSize = 500;

        /** 超长段落滑窗切分时相邻块重叠长度（字符数，保住跨块语义） */
        private int chunkOverlap = 80;

        /** 单文档提取文本字符数上限 */
        private int maxDocChars = 100_000;

        /** 单文档上传原件大小上限（MB，支持 txt/md/pdf/docx） */
        private int maxDocMb = 10;

        /** 单技能文档数上限 */
        private int maxDocsPerSkill = 20;

        /** 单技能分块总数上限（同时也是内存检索的规模上限） */
        private int maxChunksPerSkill = 600;

        /** 单次 embedding 批量请求的文本条数 */
        private int embedBatchSize = 16;

        /** embedding 调用超时秒数 */
        private int timeoutSeconds = 60;

        /** 内存向量缓存最多保留的技能数（LRU 淘汰，防多用户技能撑爆堆） */
        private int cacheMaxSkills = 16;
    }
}
