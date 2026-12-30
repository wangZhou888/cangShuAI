package com.cangshu.common.core.redis;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.BoundSetOperations;
import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Redis 通用缓存操作封装。
 */
@Component
@SuppressWarnings({"unchecked", "rawtypes"})
public class RedisCache {

    @Autowired
    public RedisTemplate<String, Object> redisTemplate;

    public <T> void setCacheObject(final String key, final T value) {
        redisTemplate.opsForValue().set(key, value);
    }

    public <T> void setCacheObject(final String key, final T value, final long timeout, final TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, Duration.ofMillis(unit.toMillis(timeout)));
    }

    public <T> void setCacheObject(final String key, final T value, final Duration timeout) {
        redisTemplate.opsForValue().set(key, value, timeout);
    }

    public boolean expire(final String key, final long timeout) {
        return expire(key, timeout, TimeUnit.SECONDS);
    }

    public boolean expire(final String key, final long timeout, final TimeUnit unit) {
        return Boolean.TRUE.equals(redisTemplate.expire(key, Duration.ofMillis(unit.toMillis(timeout))));
    }

    public long getExpire(final String key) {
        Long expire = redisTemplate.getExpire(key);
        return expire == null ? -2 : expire;
    }

    public Boolean hasKey(String key) {
        return redisTemplate.hasKey(key);
    }

    public <T> T getCacheObject(final String key) {
        ValueOperations<String, Object> operation = redisTemplate.opsForValue();
        return (T) operation.get(key);
    }

    public boolean deleteObject(final String key) {
        return Boolean.TRUE.equals(redisTemplate.delete(key));
    }

    public boolean deleteObject(final Collection<String> collection) {
        Long count = redisTemplate.delete(collection);
        return count != null && count > 0;
    }

    /** 按前缀模式匹配 key（谨慎使用，数据量大时用 scan） */
    public Collection<String> keys(final String pattern) {
        Set<String> keys = redisTemplate.keys(pattern);
        return keys == null ? Set.of() : keys;
    }

    public <T> long setCacheList(final String key, final List<T> dataList) {
        Long count = redisTemplate.opsForList().rightPushAll(key, (List<Object>) dataList);
        return count == null ? 0 : count;
    }

    public <T> List<T> getCacheList(final String key) {
        return (List<T>) redisTemplate.opsForList().range(key, 0, -1);
    }

    public <T> BoundSetOperations<String, Object> setCacheSet(final String key, final Set<T> dataSet) {
        BoundSetOperations<String, Object> operations = redisTemplate.boundSetOps(key);
        for (T value : dataSet) {
            operations.add(value);
        }
        return operations;
    }

    public <T> Set<T> getCacheSet(final String key) {
        return (Set<T>) redisTemplate.opsForSet().members(key);
    }

    public <T> void setCacheMap(final String key, final Map<String, T> dataMap) {
        if (dataMap != null) {
            redisTemplate.opsForHash().putAll(key, dataMap);
        }
    }

    public <T> Map<String, T> getCacheMap(final String key) {
        Map<Object, Object> entries = redisTemplate.opsForHash().entries(key);
        Map<String, T> result = new HashMap<>(entries.size());
        entries.forEach((k, v) -> result.put(String.valueOf(k), (T) v));
        return result;
    }

    public <T> void setCacheMapValue(final String key, final String hashKey, final T value) {
        redisTemplate.opsForHash().put(key, hashKey, value);
    }

    public <T> T getCacheMapValue(final String key, final String hashKey) {
        HashOperations<String, String, T> operations = redisTemplate.opsForHash();
        return operations.get(key, hashKey);
    }

    public <T> List<T> getMultiCacheMapValue(final String key, final Collection<Object> hashKeys) {
        HashOperations<String, Object, T> operations = redisTemplate.opsForHash();
        return operations.multiGet(key, hashKeys);
    }

    public boolean deleteCacheMapValue(final String key, final String hashKey) {
        return redisTemplate.opsForHash().delete(key, hashKey) > 0;
    }

    public long increment(final String key, final long delta) {
        Long value = redisTemplate.opsForValue().increment(key, delta);
        return value == null ? 0 : value;
    }
}