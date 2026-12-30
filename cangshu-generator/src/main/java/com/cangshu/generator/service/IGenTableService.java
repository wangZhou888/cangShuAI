package com.cangshu.generator.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.generator.domain.GenTable;
import com.mybatisflex.core.paginate.Page;

import java.util.List;
import java.util.Map;

/**
 * 代码生成业务接口。
 */
public interface IGenTableService {

    /** 已导入的生成业务表分页 */
    Page<GenTable> selectGenTablePage(GenTable genTable, PageQuery pageQuery);

    /** 数据库中可导入的表分页（information_schema） */
    Page<GenTable> selectDbTablePage(GenTable genTable, PageQuery pageQuery);

    /** 已导入的表名集合 */
    List<String> selectImportedTableNames();

    GenTable selectGenTableById(Long tableId);

    /** 导入表结构（可批量） */
    void importGenTable(String[] tableNames);

    /** 保存生成配置（表 + 字段） */
    boolean updateGenTable(GenTable genTable);

    boolean deleteGenTableByIds(Long[] tableIds);

    /** 同步数据库表结构到生成配置 */
    void syncGenTable(String tableName);

    /** 预览生成代码（模板路径 -> 代码内容） */
    Map<String, String> previewCode(Long tableId);

    /** 下载生成代码压缩包 */
    byte[] downloadCode(String[] tableNames);
}