package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysDictData;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 字典数据业务接口。
 */
public interface ISysDictDataService {

    Page<SysDictData> selectDictDataPage(SysDictData dictData, PageQuery pageQuery);

    /** 全量查询（导出用） */
    List<SysDictData> selectDictDataList(SysDictData dictData);

    SysDictData selectDictDataById(Long dictCode);

    boolean insertDictData(SysDictData dictData);

    boolean updateDictData(SysDictData dictData);

    boolean deleteDictDataByIds(Long[] dictCodes);
}