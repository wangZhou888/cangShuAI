package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysConfig;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 参数配置业务接口（含参数缓存）。
 */
public interface ISysConfigService {

    Page<SysConfig> selectConfigPage(SysConfig config, PageQuery pageQuery);

    List<SysConfig> selectConfigList(SysConfig config);

    SysConfig selectConfigById(Long configId);

    /** 按键名取参数值（优先缓存） */
    String selectConfigValueByKey(String configKey);

    boolean insertConfig(SysConfig config);

    boolean updateConfig(SysConfig config);

    boolean deleteConfigByIds(Long[] configIds);

    boolean checkConfigKeyUnique(SysConfig config);

    void loadingConfigCache();

    void clearConfigCache();

    void resetConfigCache();
}