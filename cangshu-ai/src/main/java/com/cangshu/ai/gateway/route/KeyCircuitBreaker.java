package com.cangshu.ai.gateway.route;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 密钥级内存熔断器：连续失败达到阈值后进入冷却期，冷却期内该密钥不参与路由；
 * 成功调用即清零失败计数。状态仅存内存，节点重启后自然复位，
 * 与 ai_api_key.status=2（人工/持久化熔断禁用）互为补充。
 */
@Slf4j
@Component
public class KeyCircuitBreaker {

    /** 默认失败阈值（密钥未配置 fail_threshold 时） */
    private static final int DEFAULT_FAIL_THRESHOLD = 5;
    /** 默认冷却秒数（密钥未配置 fail_timeout 时） */
    private static final int DEFAULT_COOLDOWN_SECONDS = 60;

    private static class FailState {
        final AtomicInteger failures = new AtomicInteger();
        volatile long openUntilMillis;
    }

    private final Map<Long, FailState> states = new ConcurrentHashMap<>();

    /** 是否处于熔断冷却期（冷却到期自动恢复并清零计数） */
    public boolean isOpen(Long apiKeyId) {
        FailState state = states.get(apiKeyId);
        if (state == null) {
            return false;
        }
        if (state.openUntilMillis > System.currentTimeMillis()) {
            return true;
        }
        // 冷却期已过：半开恢复，清零计数
        if (state.openUntilMillis != 0) {
            state.openUntilMillis = 0;
            state.failures.set(0);
            log.info("[AI网关熔断] 密钥[{}]冷却结束，恢复参与路由", apiKeyId);
        }
        return false;
    }

    /** 调用成功：清零该密钥的失败计数 */
    public void recordSuccess(Long apiKeyId) {
        FailState state = states.get(apiKeyId);
        if (state != null && state.failures.get() > 0) {
            log.debug("[AI网关熔断] 密钥[{}]调用成功，清零失败计数(原={})", apiKeyId, state.failures.get());
            state.failures.set(0);
            state.openUntilMillis = 0;
        }
    }

    /** 调用失败：累计失败计数，达到阈值则打开熔断并进入冷却期 */
    public void recordFailure(Long apiKeyId, Integer failThreshold, Integer failTimeout) {
        FailState state = states.computeIfAbsent(apiKeyId, id -> new FailState());
        int threshold = failThreshold == null || failThreshold <= 0 ? DEFAULT_FAIL_THRESHOLD : failThreshold;
        int cooldown = failTimeout == null || failTimeout <= 0 ? DEFAULT_COOLDOWN_SECONDS : failTimeout;
        if (state.failures.incrementAndGet() >= threshold) {
            state.openUntilMillis = System.currentTimeMillis() + cooldown * 1000L;
            log.warn("[AI网关熔断] 密钥[{}]连续失败 {} 次达阈值 {}，熔断冷却 {} 秒",
                    apiKeyId, state.failures.get(), threshold, cooldown);
        } else {
            log.debug("[AI网关熔断] 密钥[{}]失败计数 {}/{}", apiKeyId, state.failures.get(), threshold);
        }
    }
}
