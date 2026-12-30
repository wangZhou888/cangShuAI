package com.cangshu.generator.util;

import com.cangshu.common.constant.GenConstants;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.generator.config.GenConfig;
import com.cangshu.generator.domain.GenTable;
import com.cangshu.generator.domain.GenTableColumn;

import java.util.List;

/**
 * 代码生成通用工具。
 */
public final class GenUtils {

    private GenUtils() {
    }

    /** 初始化表信息 */
    public static void initTable(GenTable genTable, String operName) {
        genTable.setClassName(convertClassName(genTable.getTableName()));
        genTable.setPackageName(GenConfig.getPackageName());
        genTable.setModuleName(getModuleName(GenConfig.getPackageName()));
        genTable.setBusinessName(StringUtils.uncapitalize(genTable.getClassName()));
        genTable.setFunctionName(replaceText(genTable.getTableComment()));
        genTable.setFunctionAuthor(GenConfig.getAuthor());
        genTable.setCreateBy(operName);
    }

    /** 初始化列字段（Java 类型 / 显示类型 / 查询类型 / 默认勾选） */
    public static void initColumnField(GenTableColumn column, GenTable table) {
        String dataType = getDbType(column.getColumnType());
        column.setTableId(table.getTableId());
        column.setCreateBy(table.getCreateBy());
        column.setJavaField(StringUtils.underlineToCamel(column.getColumnName()));
        column.setJavaType(javaType(dataType));
        column.setHtmlType(htmlType(dataType));
        column.setQueryType(queryType(column.getJavaField(), dataType));
        boolean isPk = "1".equals(column.getIsPk());
        column.setIsInsert("1");
        column.setIsEdit(isPk ? "0" : "1");
        column.setIsList(isPk ? "0" : "1");
        column.setIsQuery(isPk ? "0" : "1");
    }

    public static String javaType(String dataType) {
        return switch (dataType) {
            case "tinyint", "smallint", "mediumint", "int", "integer" -> GenConstants.TYPE_INTEGER;
            case "bigint" -> GenConstants.TYPE_LONG;
            case "float", "double" -> GenConstants.TYPE_DOUBLE;
            case "decimal" -> GenConstants.TYPE_BIGDECIMAL;
            case "date" -> GenConstants.TYPE_DATE;
            case "datetime", "timestamp" -> GenConstants.TYPE_DATETIME;
            default -> GenConstants.TYPE_STRING;
        };
    }

    public static String htmlType(String dataType) {
        return switch (dataType) {
            case "text", "tinytext", "mediumtext", "longtext" -> GenConstants.HTML_TEXTAREA;
            case "date", "datetime", "timestamp" -> GenConstants.HTML_DATETIME;
            default -> GenConstants.HTML_INPUT;
        };
    }

    public static String queryType(String javaField, String dataType) {
        if (GenConstants.COLUMN_TYPE_TIME.contains(dataType) || "date".equals(dataType)) {
            return GenConstants.QUERY_BETWEEN;
        }
        String lower = javaField.toLowerCase();
        if (lower.endsWith("name") || lower.endsWith("title")) {
            return GenConstants.QUERY_LIKE;
        }
        return GenConstants.QUERY_EQ;
    }

    /** 列类型：varchar(64) -> varchar，bigint unsigned -> bigint */
    public static String getDbType(String columnType) {
        if (StringUtils.isBlank(columnType)) {
            return GenConstants.TYPE_STRING.toLowerCase();
        }
        String type = StringUtils.substringBefore(columnType, "(").trim();
        return (type.contains(" ") ? StringUtils.substringBefore(type, " ") : type).toLowerCase();
    }

    public static boolean arraysContains(List<String> list, String key) {
        return list.stream().anyMatch(item -> item.equalsIgnoreCase(key));
    }

    /** 表名转实体类名（去前缀 + 驼峰 + 首字母大写） */
    public static String convertClassName(String tableName) {
        return StringUtils.capitalize(StringUtils.underlineToCamel(getBusinessName(tableName)));
    }

    /** 去表前缀后的业务表名（保持下划线格式） */
    public static String getBusinessName(String tableName) {
        String name = tableName;
        String prefix = GenConfig.getTablePrefix();
        if (GenConfig.isAutoRemovePre() && StringUtils.isNotBlank(prefix) && name.startsWith(prefix)) {
            name = name.substring(prefix.length());
        }
        return name;
    }

    /** 包路径最后一段作为模块名（com.cangshu.business -> business） */
    public static String getModuleName(String packageName) {
        String module = StringUtils.substringAfterLast(packageName, ".");
        return StringUtils.isBlank(module) ? packageName : module;
    }

    /** 表注释转功能名（去掉"表"字） */
    public static String replaceText(String text) {
        if (StringUtils.isBlank(text)) {
            return "数据";
        }
        String clean = text.replace("表", "").trim();
        return StringUtils.isBlank(clean) ? "数据" : clean;
    }
}