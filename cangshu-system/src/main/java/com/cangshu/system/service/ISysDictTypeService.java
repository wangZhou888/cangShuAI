package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysDictData;
import com.cangshu.system.domain.SysDictType;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 字典类型业务接口（含字典缓存）。
 */
public interface ISysDictTypeService {

    Page<SysDictType> selectDictTypePage(SysDictType dictType, PageQuery pageQuery);

    List<SysDictType> selectDictTypeAll();

    SysDictType selectDictTypeById(Long dictId);

    SysDictType selectDictTypeByType(String dictType);

    boolean insertDictType(SysDictType dictType);

    boolean updateDictType(SysDictType dictType);

    boolean deleteDictTypeByIds(Long[] dictIds);

    boolean checkDictTypeUnique(SysDictType dictType);

    /** 按类型查字典数据（优先缓存） */
    List<SysDictData> selectDictDataByType(String dictType);

    /** 字典值 -> 字典标签（Excel 导出翻译） */
    String selectDictLabel(String dictType, String dictValue);

    /** 字典标签 -> 字典值（Excel 导入翻译） */
    String selectDictValue(String dictType, String dictLabel);

    /** 加载字典缓存 */
    void loadingDictCache();

    /** 清空字典缓存 */
    void clearDictCache();

    /** 重置字典缓存 */
    void resetDictCache();
}