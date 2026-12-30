package com.cangshu.system.service.impl;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysConfig;
import com.cangshu.system.domain.table.SysConfigTableDef;
import com.cangshu.system.mapper.SysConfigMapper;
import com.cangshu.system.service.ISysConfigService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 参数配置业务实现（含 Redis 缓存）。
 */
@Slf4j
@Service
public class SysConfigServiceImpl implements ISysConfigService {

    @Autowired
    private SysConfigMapper configMapper;

    @Autowired
    private RedisCache redisCache;

    @Override
    public Page<SysConfig> selectConfigPage(SysConfig config, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(config);
        QueryUtils.applyOrderBy(query, pageQuery, SysConfigTableDef.SYS_CONFIG.CONFIG_ID, false);
        return configMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysConfig> selectConfigList(SysConfig config) {
        QueryWrapper query = buildQuery(config);
        query.orderBy(SysConfigTableDef.SYS_CONFIG.CONFIG_ID, false);
        return configMapper.selectListByQuery(query);
    }

    @Override
    public SysConfig selectConfigById(Long configId) {
        return configMapper.selectOneById(configId);
    }

    @Override
    public String selectConfigValueByKey(String configKey) {
        if (StringUtils.isBlank(configKey)) {
            return null;
        }
        String cacheKey = cacheKey(configKey);
        Object cached = redisCache.getCacheObject(cacheKey);
        if (cached != null) {
            return cached.toString();
        }
        SysConfig config = configMapper.selectOneByQuery(
                QueryWrapper.create().where(SysConfigTableDef.SYS_CONFIG.CONFIG_KEY.eq(configKey)));
        if (config != null) {
            redisCache.setCacheObject(cacheKey, config.getConfigValue());
            return config.getConfigValue();
        }
        return null;
    }

    @Override
    public boolean insertConfig(SysConfig config) {
        if (!checkConfigKeyUnique(config)) {
            throw new ServiceException("新增参数'" + config.getConfigName() + "'失败，参数键名已存在");
        }
        AuditUtils.fillCreate(config);
        boolean result = configMapper.insertSelective(config) > 0;
        if (result) {
            redisCache.setCacheObject(cacheKey(config.getConfigKey()), config.getConfigValue());
        }
        return result;
    }

    @Override
    public boolean updateConfig(SysConfig config) {
        if (!checkConfigKeyUnique(config)) {
            throw new ServiceException("修改参数'" + config.getConfigName() + "'失败，参数键名已存在");
        }
        SysConfig oldConfig = configMapper.selectOneById(config.getConfigId());
        AuditUtils.fillUpdate(config);
        boolean result = configMapper.update(config, true) > 0;
        if (result) {
            if (oldConfig != null) {
                redisCache.deleteObject(cacheKey(oldConfig.getConfigKey()));
            }
            redisCache.setCacheObject(cacheKey(config.getConfigKey()), config.getConfigValue());
        }
        return result;
    }

    @Override
    public boolean deleteConfigByIds(Long[] configIds) {
        for (Long configId : configIds) {
            SysConfig config = configMapper.selectOneById(configId);
            if (config == null) {
                continue;
            }
            if ("Y".equals(config.getConfigType())) {
                throw new ServiceException("内置参数【" + config.getConfigKey() + "】不能删除");
            }
            configMapper.deleteById(configId);
            redisCache.deleteObject(cacheKey(config.getConfigKey()));
        }
        return true;
    }

    @Override
    public boolean checkConfigKeyUnique(SysConfig config) {
        SysConfigTableDef table = SysConfigTableDef.SYS_CONFIG;
        QueryWrapper query = QueryWrapper.create().where(table.CONFIG_KEY.eq(config.getConfigKey()));
        if (config.getConfigId() != null) {
            query.and(table.CONFIG_ID.ne(config.getConfigId()));
        }
        return configMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public void loadingConfigCache() {
        List<SysConfig> configs = configMapper.selectListByQuery(QueryWrapper.create());
        for (SysConfig config : configs) {
            redisCache.setCacheObject(cacheKey(config.getConfigKey()), config.getConfigValue());
        }
        log.info("加载参数缓存 {} 条", configs.size());
    }

    @Override
    public void clearConfigCache() {
        var keys = redisCache.keys(CacheConstants.SYS_CONFIG_KEY + "*");
        if (!keys.isEmpty()) {
            redisCache.deleteObject(keys);
        }
    }

    @Override
    public void resetConfigCache() {
        clearConfigCache();
        loadingConfigCache();
    }

    private QueryWrapper buildQuery(SysConfig config) {
        SysConfigTableDef table = SysConfigTableDef.SYS_CONFIG;
        QueryWrapper query = QueryWrapper.create()
                .where(table.CONFIG_NAME.like(config.getConfigName()).when(StringUtils.isNotBlank(config.getConfigName())))
                .and(table.CONFIG_KEY.like(config.getConfigKey()).when(StringUtils.isNotBlank(config.getConfigKey())))
                .and(table.CONFIG_TYPE.eq(config.getConfigType()).when(StringUtils.isNotBlank(config.getConfigType())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, config.getParams());
        return query;
    }

    private String cacheKey(String configKey) {
        return CacheConstants.SYS_CONFIG_KEY + configKey;
    }
}