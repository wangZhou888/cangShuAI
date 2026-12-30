package com.cangshu.system.service.impl;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysDictData;
import com.cangshu.system.domain.table.SysDictDataTableDef;
import com.cangshu.system.mapper.SysDictDataMapper;
import com.cangshu.system.service.ISysDictDataService;
import com.cangshu.system.service.ISysDictTypeService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 字典数据业务实现。
 */
@Service
public class SysDictDataServiceImpl implements ISysDictDataService {

    @Autowired
    private SysDictDataMapper dictDataMapper;

    @Autowired
    private ISysDictTypeService dictTypeService;

    @Override
    public Page<SysDictData> selectDictDataPage(SysDictData dictData, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(dictData);
        QueryUtils.applyOrderBy(query, pageQuery, SysDictDataTableDef.SYS_DICT_DATA.DICT_SORT, true);
        return dictDataMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysDictData> selectDictDataList(SysDictData dictData) {
        return dictDataMapper.selectListByQuery(
                buildQuery(dictData).orderBy(SysDictDataTableDef.SYS_DICT_DATA.DICT_SORT, true));
    }

    @Override
    public SysDictData selectDictDataById(Long dictCode) {
        return dictDataMapper.selectOneById(dictCode);
    }

    @Override
    public boolean insertDictData(SysDictData dictData) {
        AuditUtils.fillCreate(dictData);
        boolean result = dictDataMapper.insertSelective(dictData) > 0;
        if (result) {
            dictTypeService.resetDictCache();
        }
        return result;
    }

    @Override
    public boolean updateDictData(SysDictData dictData) {
        AuditUtils.fillUpdate(dictData);
        boolean result = dictDataMapper.update(dictData, true) > 0;
        if (result) {
            dictTypeService.resetDictCache();
        }
        return result;
    }

    @Override
    public boolean deleteDictDataByIds(Long[] dictCodes) {
        dictDataMapper.deleteBatchByIds(java.util.Arrays.asList(dictCodes));
        dictTypeService.resetDictCache();
        return true;
    }

    private QueryWrapper buildQuery(SysDictData dictData) {
        SysDictDataTableDef table = SysDictDataTableDef.SYS_DICT_DATA;
        QueryWrapper query = QueryWrapper.create()
                .where(table.DICT_TYPE.eq(dictData.getDictType()).when(StringUtils.isNotBlank(dictData.getDictType())))
                .and(table.DICT_LABEL.like(dictData.getDictLabel()).when(StringUtils.isNotBlank(dictData.getDictLabel())))
                .and(table.STATUS.eq(dictData.getStatus()).when(StringUtils.isNotBlank(dictData.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, dictData.getParams());
        return query;
    }
}