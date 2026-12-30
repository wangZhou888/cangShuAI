package com.cangshu.ai.gateway.route;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.ai.domain.table.AiApiKeyTableDef;
import com.cangshu.ai.enums.ApiKeyStatus;
import com.cangshu.ai.mapper.AiApiKeyMapper;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 密钥路由选型：按「当前用户 + 厂商 + 模型」筛出可用密钥（状态正常、未过期、
 * 未绑定或绑定目标模型），剔除熔断冷却中的密钥后，按负载权重做不放回加权抽样，
 * 产出主选 + 故障转移备援的候选顺序（Nginx 加权轮询的不放回简化版：
 * 单次请求内即完成负载均衡与 failover 排序，无需跨请求共享轮询状态）。
 */
@Slf4j
@Component
public class ApiKeyRouter {

    @Autowired
    private AiApiKeyMapper aiApiKeyMapper;

    @Autowired
    private KeyCircuitBreaker circuitBreaker;

    /**
     * 选出候选密钥的调用顺序。
     *
     * @param userId   当前登录用户ID（数据隔离：只在本人密钥内路由）
     * @param vendorId 厂商ID
     * @param modelId  模型ID
     * @param limit    最多返回个数（网关单次请求最大尝试次数）
     */
    public List<AiApiKey> selectOrder(Long userId, Long vendorId, Long modelId, int limit) {
        AiApiKeyTableDef table = AiApiKeyTableDef.AI_API_KEY;
        List<AiApiKey> candidates = aiApiKeyMapper.selectListByQuery(QueryWrapper.create()
                .where(table.USER_ID.eq(userId))
                .and(table.VENDOR_ID.eq(vendorId))
                .and(table.STATUS.eq(ApiKeyStatus.NORMAL.getCode()))
                // 未绑定模型的密钥可服务该厂商全部模型；绑定了其他模型的密钥不参与
                .and(table.BIND_MODEL_ID.isNull().or(table.BIND_MODEL_ID.eq(modelId)))
                .and(table.EXPIRE_TIME.isNull().or(table.EXPIRE_TIME.gt(LocalDateTime.now()))));
        if (candidates != null && candidates.isEmpty()) {
            log.warn("[AI网关路由] 无可用密钥 userId={}, vendorId={}, modelId={}（状态/有效期/模型绑定均不满足）",
                    userId, vendorId, modelId);
            throw new ServiceException("当前用户在该厂商下无可用密钥（请检查密钥状态与有效期）");
        }
        List<AiApiKey> healthy = null;
        if (candidates != null) {
            healthy = candidates.stream()
                    .filter(key -> !circuitBreaker.isOpen(key.getId()))
                    .toList();
        }
        if (healthy != null && healthy.isEmpty()) {
            log.warn("[AI网关路由] 全部密钥熔断开中 userId={}, vendorId={}, modelId={}, 候选={}",
                    userId, vendorId, modelId, candidates.size());
            throw new ServiceException("该厂商下所有密钥均处于熔断冷却中，请稍后重试");
        }
        if (log.isDebugEnabled()) {
            if (candidates != null) {
                log.debug("[AI网关路由] userId={}, vendorId={}, modelId={}, 候选={}, 健康={}, 返回={}",
                        userId, vendorId, modelId, candidates.size(), healthy.size(),
                        Math.min(limit, healthy.size()));
            }
        }
        if (healthy != null) {
            return weightedSampleWithoutReplacement(healthy, Math.min(limit, healthy.size()));
        }
        return  new ArrayList<>();
    }

    /** 不放回加权随机抽样：每轮按剩余权重随机选中一个，权重取不到时按 1 处理 */
    private List<AiApiKey> weightedSampleWithoutReplacement(List<AiApiKey> keys, int count) {
        List<AiApiKey> pool = new ArrayList<>(keys);
        List<AiApiKey> order = new ArrayList<>(count);
        while (order.size() < count && !pool.isEmpty()) {
            int totalWeight = pool.stream().mapToInt(this::effectiveWeight).sum();
            int hit = ThreadLocalRandom.current().nextInt(totalWeight);
            AiApiKey picked = null;
            for (AiApiKey key : pool) {
                hit -= effectiveWeight(key);
                if (hit < 0) {
                    picked = key;
                    break;
                }
            }
            order.add(picked);
            pool.remove(picked);
        }
        return order;
    }

    private int effectiveWeight(AiApiKey key) {
        Integer weight = key.getWeight();
        return weight == null || weight <= 0 ? 1 : weight;
    }

    /** 供上层做熔断/日志展示用的密钥标识（别名优先，退化到ID） */
    public static String describe(AiApiKey key) {
        return StringUtils.isNotBlank(key.getKeyAlias()) ? key.getKeyAlias() : "key-" + key.getId();
    }
}
