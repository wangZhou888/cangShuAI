package com.cangshu.generator.service.impl;

import com.cangshu.common.constant.GenConstants;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.generator.domain.GenTable;
import com.cangshu.generator.domain.GenTableColumn;
import com.cangshu.generator.domain.table.GenTableColumnTableDef;
import com.cangshu.generator.domain.table.GenTableTableDef;
import com.cangshu.generator.mapper.GenTableColumnMapper;
import com.cangshu.generator.mapper.GenTableMapper;
import com.cangshu.generator.service.IGenTableService;
import com.cangshu.generator.util.GenUtils;
import com.cangshu.generator.util.VelocityInitializer;
import com.cangshu.generator.util.VelocityUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryTable;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.row.Db;
import com.mybatisflex.core.row.Row;
import jakarta.annotation.PostConstruct;
import org.apache.velocity.VelocityContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 代码生成业务实现。
 */
@Service
public class GenTableServiceImpl implements IGenTableService {

    private static final QueryTable DB_TABLES = new QueryTable("information_schema", "tables");
    private static final QueryTable DB_COLUMNS = new QueryTable("information_schema", "columns");
    private static final String TABLE_NAME_PATTERN = "[A-Za-z0-9_]+";

    @Autowired
    private GenTableMapper genTableMapper;

    @Autowired
    private GenTableColumnMapper genTableColumnMapper;

    @PostConstruct
    public void init() {
        VelocityInitializer.initVelocity();
    }

    @Override
    public Page<GenTable> selectGenTablePage(GenTable genTable, PageQuery pageQuery) {
        GenTableTableDef table = GenTableTableDef.GEN_TABLE;
        QueryWrapper query = QueryWrapper.create()
                .where(table.TABLE_NAME.like(genTable.getTableName()).when(StringUtils.isNotBlank(genTable.getTableName())))
                .and(table.TABLE_COMMENT.like(genTable.getTableComment()).when(StringUtils.isNotBlank(genTable.getTableComment())));
        QueryUtils.applyOrderBy(query, pageQuery, table.TABLE_ID, false);
        return genTableMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public Page<GenTable> selectDbTablePage(GenTable genTable, PageQuery pageQuery) {
        Page<GenTable> page = pageQuery.page();
        Object total = Db.selectObject(dbTableQuery(genTable).select("count(*)"));
        page.setTotalRow(total == null ? 0 : ((Number) total).longValue());
        long offset = (page.getPageNumber() - 1) * page.getPageSize();
        List<Row> rows = Db.selectListByQuery(dbTableQuery(genTable)
                .select("table_name", "table_comment", "create_time", "update_time")
                .orderBy("table_name", true)
                .limit(offset, page.getPageSize()));
        page.setRecords(rows.stream().map(this::toDbTable).toList());
        return page;
    }

    @Override
    public List<String> selectImportedTableNames() {
        QueryWrapper query = QueryWrapper.create().select(GenTableTableDef.GEN_TABLE.TABLE_NAME);
        return Objects.requireNonNull(genTableMapper.selectListByQuery(query)).stream()
                .map(GenTable::getTableName)
                .toList();
    }

    @Override
    public GenTable selectGenTableById(Long tableId) {
        GenTable table = genTableMapper.selectOneById(tableId);
        if (table != null) {
            List<GenTableColumn> columns = selectColumns(tableId);
            table.setColumns(columns);
            table.setPkColumn(columns.stream()
                    .filter(column -> "1".equals(column.getIsPk()))
                    .findFirst()
                    .orElse(null));
        }
        return table;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importGenTable(String[] tableNames) {
        for (String tableName : tableNames) {
            validateTableName(tableName);
            if (selectGenTableByName(tableName) != null) {
                throw new ServiceException("表[" + tableName + "]已导入，请勿重复导入");
            }
            Row tableRow = queryDbTable(tableName);
            if (tableRow == null) {
                throw new ServiceException("表[" + tableName + "]不存在");
            }
            GenTable table = new GenTable();
            table.setTableName(tableName);
            table.setTableComment(rowString(tableRow, "table_comment"));
            table.setTplCategory(GenConstants.TPL_CRUD);
            table.setTplWebType("element-plus");
            table.setGenType("0");
            GenUtils.initTable(table, currentUsername());
            AuditUtils.fillCreate(table);
            genTableMapper.insertSelective(table);

            List<GenTableColumn> columns = buildDbColumns(tableName, table);
            if (columns.stream().noneMatch(column -> "1".equals(column.getIsPk()))) {
                throw new ServiceException("表[" + tableName + "]没有主键，无法生成代码");
            }
            columns.forEach(genTableColumnMapper::insertSelective);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateGenTable(GenTable genTable) {
        AuditUtils.fillUpdate(genTable);
        genTableMapper.update(genTable, true);
        List<GenTableColumn> columns = genTable.getColumns();
        if (columns != null) {
            for (GenTableColumn column : columns) {
                column.setTableId(genTable.getTableId());
                if (column.getColumnId() == null) {
                    AuditUtils.fillCreate(column);
                    genTableColumnMapper.insertSelective(column);
                } else {
                    AuditUtils.fillUpdate(column);
                    genTableColumnMapper.update(column, true);
                }
            }
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteGenTableByIds(Long[] tableIds) {
        List<Long> ids = Arrays.asList(tableIds);
        genTableMapper.deleteBatchByIds(ids);
        genTableColumnMapper.deleteByQuery(QueryWrapper.create()
                .where(GenTableColumnTableDef.GEN_TABLE_COLUMN.TABLE_ID.in(ids)));
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void syncGenTable(String tableName) {
        validateTableName(tableName);
        GenTable table = selectGenTableByName(tableName);
        if (table == null) {
            throw new ServiceException("表[" + tableName + "]未导入");
        }
        List<GenTableColumn> existing = selectColumns(table.getTableId());
        Map<String, GenTableColumn> existingMap = existing.stream()
                .collect(Collectors.toMap(GenTableColumn::getColumnName, Function.identity()));
        Set<String> dbColumnNames = new HashSet<>();
        for (GenTableColumn dbColumn : buildDbColumns(tableName, table)) {
            dbColumnNames.add(dbColumn.getColumnName());
            GenTableColumn exist = existingMap.get(dbColumn.getColumnName());
            if (exist == null) {
                dbColumn.setTableId(table.getTableId());
                AuditUtils.fillCreate(dbColumn);
                genTableColumnMapper.insertSelective(dbColumn);
            } else {
                exist.setColumnType(dbColumn.getColumnType());
                exist.setColumnComment(dbColumn.getColumnComment());
                exist.setJavaType(dbColumn.getJavaType());
                exist.setIsPk(dbColumn.getIsPk());
                exist.setIsIncrement(dbColumn.getIsIncrement());
                exist.setIsRequired(dbColumn.getIsRequired());
                exist.setSort(dbColumn.getSort());
                AuditUtils.fillUpdate(exist);
                genTableColumnMapper.update(exist, true);
            }
        }
        List<Long> removeIds = existing.stream()
                .filter(column -> !dbColumnNames.contains(column.getColumnName()))
                .map(GenTableColumn::getColumnId)
                .toList();
        if (!removeIds.isEmpty()) {
            genTableColumnMapper.deleteBatchByIds(removeIds);
        }
    }

    @Override
    public Map<String, String> previewCode(Long tableId) {
        GenTable table = loadTableForGen(tableId);
        VelocityContext context = VelocityUtils.prepareContext(table);
        Map<String, String> codes = new LinkedHashMap<>();
        for (String template : VelocityUtils.getTemplateList(table).keySet()) {
            codes.put(template, VelocityUtils.getTemplateCode(template, context));
        }
        return codes;
    }

    @Override
    public byte[] downloadCode(String[] tableNames) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(outputStream)) {
            boolean multi = tableNames.length > 1;
            for (String tableName : tableNames) {
                validateTableName(tableName);
                GenTable table = selectGenTableByName(tableName);
                if (table == null) {
                    throw new ServiceException("表[" + tableName + "]未导入");
                }
                List<GenTableColumn> columns = selectColumns(table.getTableId());
                table.setColumns(columns);
                table.setPkColumn(columns.stream()
                        .filter(column -> "1".equals(column.getIsPk()))
                        .findFirst()
                        .orElse(null));
                VelocityContext context = VelocityUtils.prepareContext(table);
                for (Map.Entry<String, String> entry : VelocityUtils.getTemplateList(table).entrySet()) {
                    String code = VelocityUtils.getTemplateCode(entry.getKey(), context);
                    zip.putNextEntry(new ZipEntry(multi ? tableName + "/" + entry.getValue() : entry.getValue()));
                    zip.write(code.getBytes(StandardCharsets.UTF_8));
                    zip.closeEntry();
                }
            }
        } catch (IOException e) {
            throw new ServiceException("下载代码失败：" + e.getMessage(), e);
        }
        return outputStream.toByteArray();
    }

    private GenTable selectGenTableByName(String tableName) {
        return genTableMapper.selectOneByQuery(QueryWrapper.create()
                .where(GenTableTableDef.GEN_TABLE.TABLE_NAME.eq(tableName)));
    }

    private List<GenTableColumn> selectColumns(Long tableId) {
        return genTableColumnMapper.selectListByQuery(QueryWrapper.create()
                .where(GenTableColumnTableDef.GEN_TABLE_COLUMN.TABLE_ID.eq(tableId))
                .orderBy(GenTableColumnTableDef.GEN_TABLE_COLUMN.SORT, true));
    }

    private List<GenTableColumn> buildDbColumns(String tableName, GenTable table) {
        List<GenTableColumn> columns = new ArrayList<>();
        for (Row row : queryDbColumns(tableName)) {
            String columnName = StringUtils.lowerCase(rowString(row, "column_name"));
            if (GenConstants.EXCLUDE_COLUMNS.contains(columnName)
                    || GenConstants.BASE_ENTITY_COLUMNS.contains(columnName)) {
                continue;
            }
            columns.add(toGenTableColumn(row, columnName, table));
        }
        return columns;
    }

    private GenTableColumn toGenTableColumn(Row row, String columnName, GenTable table) {
        GenTableColumn column = new GenTableColumn();
        boolean pk = "PRI".equalsIgnoreCase(rowString(row, "column_key"));
        column.setColumnName(columnName);
        column.setColumnComment(rowString(row, "column_comment"));
        column.setColumnType(rowString(row, "column_type"));
        column.setIsPk(pk ? "1" : "0");
        column.setIsIncrement("auto_increment".equalsIgnoreCase(rowString(row, "extra")) ? "1" : "0");
        column.setIsRequired(!pk && "NO".equalsIgnoreCase(rowString(row, "is_nullable")) ? "1" : "0");
        column.setSort(rowLong(row));
        GenUtils.initColumnField(column, table);
        AuditUtils.fillCreate(column);
        return column;
    }

    private GenTable toDbTable(Row row) {
        GenTable table = new GenTable();
        table.setTableName(rowString(row, "table_name"));
        table.setTableComment(rowString(row, "table_comment"));
        table.setCreateTime(toLocalDateTime(rowDate(row, "create_time")));
        table.setUpdateTime(toLocalDateTime(rowDate(row, "update_time")));
        return table;
    }

    /** 从 information_schema 的 Row 中按列名取值（数据库返回的列名可能为大写，需忽略大小写） */
    private static String rowString(Row row, String key) {
        Object value = row.getIgnoreCase(key);
        return value == null ? null : value.toString();
    }

    /** 从 information_schema 的 Row 中按列名取 Long 值（忽略大小写） */
    private static Long rowLong(Row row) {
        Object value = row.getIgnoreCase("ordinal_position");
        return value == null ? null : Long.valueOf(value.toString());
    }

    /** 从 information_schema 的 Row 中按列名取 Date 值（忽略大小写） */
    private static Date rowDate(Row row, String key) {
        Object value = row.getIgnoreCase(key);
        return value instanceof Date date ? date : null;
    }

    private QueryWrapper dbTableQuery(GenTable genTable) {
        QueryWrapper query = QueryWrapper.create()
                .from(DB_TABLES)
                .where("table_schema = (select database())")
                .and("table_name not like 'qrtz_%'")
                .and("table_name not like 'gen_%'")
                .and("table_name not in (select table_name from gen_table)");
        if (StringUtils.isNotBlank(genTable.getTableName())) {
            query.and("table_name like ?", "%" + genTable.getTableName().trim() + "%");
        }
        if (StringUtils.isNotBlank(genTable.getTableComment())) {
            query.and("table_comment like ?", "%" + genTable.getTableComment().trim() + "%");
        }
        return query;
    }

    private Row queryDbTable(String tableName) {
        return Db.selectOneByQuery(QueryWrapper.create()
                .from(DB_TABLES)
                .select("table_name", "table_comment")
                .where("table_schema = (select database())")
                .and("table_name = ?", tableName));
    }

    private List<Row> queryDbColumns(String tableName) {
        return Db.selectListByQuery(QueryWrapper.create()
                .from(DB_COLUMNS)
                .select("column_name", "column_comment", "column_type", "is_nullable", "column_key", "extra", "ordinal_position")
                .where("table_schema = (select database())")
                .and("table_name = ?", tableName)
                .orderBy("ordinal_position", true));
    }

    private GenTable loadTableForGen(Long tableId) {
        GenTable table = selectGenTableById(tableId);
        if (table == null) {
            throw new ServiceException("生成配置不存在：" + tableId);
        }
        if (table.getPkColumn() == null) {
            throw new ServiceException("表[" + table.getTableName() + "]未配置主键，无法生成代码");
        }
        return table;
    }

    private void validateTableName(String tableName) {
        if (StringUtils.isBlank(tableName) || !tableName.matches(TABLE_NAME_PATTERN)) {
            throw new ServiceException("非法表名：" + tableName);
        }
    }

    private String currentUsername() {
        try {
            return SecurityUtils.getUsername();
        } catch (RuntimeException e) {
            return "system";
        }
    }

    private static LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }
}