package com.cangshu.system.service.impl;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysDictData;
import com.cangshu.system.domain.SysDictType;
import com.cangshu.system.domain.table.SysDictDataTableDef;
import com.cangshu.system.domain.table.SysDictTypeTableDef;
import com.cangshu.system.mapper.SysDictDataMapper;
import com.cangshu.system.mapper.SysDictTypeMapper;
import com.cangshu.system.service.ISysDictTypeService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 字典类型业务实现（含字典缓存）。
 */
@Slf4j
@Service
public class SysDictTypeServiceImpl implements ISysDictTypeService {

    @Autowired
    private SysDictTypeMapper dictTypeMapper;

    @Autowired
    private SysDictDataMapper dictDataMapper;

    @Autowired
    private RedisCache redisCache;

    @PostConstruct
    public void init() {
        try {
            loadingDictCache();
        } catch (Exception e) {
            log.warn("初始化字典缓存失败，可稍后手动刷新：{}", e.getMessage());
        }
    }

    @Override
    public Page<SysDictType> selectDictTypePage(SysDictType dictType, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(dictType);
        QueryUtils.applyOrderBy(query, pageQuery, SysDictTypeTableDef.SYS_DICT_TYPE.DICT_ID, false);
        return dictTypeMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysDictType> selectDictTypeAll() {
        return dictTypeMapper.selectListByQuery(QueryWrapper.create().orderBy(SysDictTypeTableDef.SYS_DICT_TYPE.DICT_ID, true));
    }

    @Override
    public SysDictType selectDictTypeById(Long dictId) {
        return dictTypeMapper.selectOneById(dictId);
    }

    @Override
    public SysDictType selectDictTypeByType(String dictType) {
        return dictTypeMapper.selectOneByQuery(
                QueryWrapper.create().where(SysDictTypeTableDef.SYS_DICT_TYPE.DICT_TYPE.eq(dictType)));
    }

    @Override
    public boolean insertDictType(SysDictType dictType) {
        if (!checkDictTypeUnique(dictType)) {
            throw new ServiceException("新增字典'" + dictType.getDictName() + "'失败，字典类型已存在");
        }
        AuditUtils.fillCreate(dictType);
        return dictTypeMapper.insertSelective(dictType) > 0;
    }

    @Override
    public boolean updateDictType(SysDictType dictType) {
        if (!checkDictTypeUnique(dictType)) {
            throw new ServiceException("修改字典'" + dictType.getDictName() + "'失败，字典类型已存在");
        }
        SysDictType old = dictTypeMapper.selectOneById(dictType.getDictId());
        if (old == null) {
            throw new ServiceException("字典类型不存在");
        }
        AuditUtils.fillUpdate(dictType);
        boolean result = dictTypeMapper.update(dictType, true) > 0;
        if (result && !old.getDictType().equals(dictType.getDictType())) {
            // 类型名变化时同步字典数据的类型字段
            SysDictData update = new SysDictData();
            update.setDictType(dictType.getDictType());
            dictDataMapper.updateByQuery(update, true,
                    QueryWrapper.create().where(SysDictDataTableDef.SYS_DICT_DATA.DICT_TYPE.eq(old.getDictType())));
        }
        return result;
    }

    @Override
    public boolean deleteDictTypeByIds(Long[] dictIds) {
        if (dictIds == null || dictIds.length == 0) {
            throw new ServiceException("请选择要删除的字典类型");
        }
        for (Long dictId : dictIds) {
            SysDictType dictType = dictTypeMapper.selectOneById(dictId);
            if (dictType == null) {
                continue;
            }
            dictTypeMapper.deleteById(dictId);
            dictDataMapper.deleteByQuery(
                    QueryWrapper.create().where(SysDictDataTableDef.SYS_DICT_DATA.DICT_TYPE.eq(dictType.getDictType())));
        }
        resetDictCache();
        return true;
    }

    @Override
    public boolean checkDictTypeUnique(SysDictType dictType) {
        SysDictTypeTableDef table = SysDictTypeTableDef.SYS_DICT_TYPE;
        QueryWrapper query = QueryWrapper.create().where(table.DICT_TYPE.eq(dictType.getDictType()));
        if (dictType.getDictId() != null) {
            query.and(table.DICT_ID.ne(dictType.getDictId()));
        }
        return dictTypeMapper.selectCountByQuery(query) == 0;
    }

    @Override
    public List<SysDictData> selectDictDataByType(String dictType) {
        if (StringUtils.isBlank(dictType)) {
            return new ArrayList<>();
        }
        String cacheKey = cacheKey(dictType);
        Object cached = redisCache.getCacheObject(cacheKey);
        if (cached instanceof List<?> list) {
            @SuppressWarnings("unchecked")
            List<SysDictData> result = (List<SysDictData>) list;
            return result;
        }
        List<SysDictData> dictDatas = dictDataMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(SysDictDataTableDef.SYS_DICT_DATA.DICT_TYPE.eq(dictType))
                        .orderBy(SysDictDataTableDef.SYS_DICT_DATA.DICT_SORT, true));
        redisCache.setCacheObject(cacheKey, dictDatas);
        return dictDatas;
    }

    @Override
    public String selectDictLabel(String dictType, String dictValue) {
        return selectDictDataByType(dictType).stream()
                .filter(data -> Objects.equals(data.getDictValue(), dictValue))
                .map(SysDictData::getDictLabel)
                .findFirst()
                .orElse(StringUtils.EMPTY);
    }

    @Override
    public String selectDictValue(String dictType, String dictLabel) {
        return selectDictDataByType(dictType).stream()
                .filter(data -> Objects.equals(data.getDictLabel(), dictLabel))
                .map(SysDictData::getDictValue)
                .findFirst()
                .orElse(StringUtils.EMPTY);
    }

    @Override
    public void loadingDictCache() {
        List<SysDictType> dictTypes = dictTypeMapper.selectListByQuery(QueryWrapper.create());
        for (SysDictType dictType : dictTypes) {
            List<SysDictData> dictDatas = dictDataMapper.selectListByQuery(
                    QueryWrapper.create()
                            .where(SysDictDataTableDef.SYS_DICT_DATA.DICT_TYPE.eq(dictType.getDictType()))
                            .orderBy(SysDictDataTableDef.SYS_DICT_DATA.DICT_SORT, true));
            redisCache.setCacheObject(cacheKey(dictType.getDictType()), dictDatas);
        }
        log.info("加载字典缓存 {} 组", dictTypes.size());
    }

    @Override
    public void clearDictCache() {
        var keys = redisCache.keys(CacheConstants.SYS_DICT_KEY + "*");
        if (!keys.isEmpty()) {
            redisCache.deleteObject(keys);
        }
    }

    @Override
    public void resetDictCache() {
        clearDictCache();
        loadingDictCache();
    }

    private QueryWrapper buildQuery(SysDictType dictType) {
        SysDictTypeTableDef table = SysDictTypeTableDef.SYS_DICT_TYPE;
        QueryWrapper query = QueryWrapper.create()
                .where(table.DICT_NAME.like(dictType.getDictName()).when(StringUtils.isNotBlank(dictType.getDictName())))
                .and(table.DICT_TYPE.like(dictType.getDictType()).when(StringUtils.isNotBlank(dictType.getDictType())))
                .and(table.STATUS.eq(dictType.getStatus()).when(StringUtils.isNotBlank(dictType.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, dictType.getParams());
        return query;
    }

    private String cacheKey(String dictType) {
        return CacheConstants.SYS_DICT_KEY + dictType;
    }
}