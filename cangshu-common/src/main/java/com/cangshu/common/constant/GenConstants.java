package com.cangshu.common.constant;

import java.util.List;

/**
 * 代码生成常量。
 */
public interface GenConstants {

    /** 单表（增删改查） */
    String TPL_CRUD = "crud";
    /** 树表（增删改查） */
    String TPL_TREE = "tree";
    /** 主子表（增删改查） */
    String TPL_SUB = "sub";

    /** 表名字段名 */
    String GEN_TABLE_NAME = "tableName";
    String GEN_TABLE_COMMENT = "tableComment";
    String GEN_FUNCTION_NAME = "functionName";
    String GEN_MODULE_NAME = "moduleName";
    String GEN_BUSINESS_NAME = "businessName";
    String GEN_AUTHOR = "author";

    /** Java 类型 */
    String TYPE_STRING = "String";
    String TYPE_INTEGER = "Integer";
    String TYPE_LONG = "Long";
    String TYPE_DOUBLE = "Double";
    String TYPE_BIGDECIMAL = "BigDecimal";
    String TYPE_DATE = "LocalDate";
    String TYPE_DATETIME = "LocalDateTime";

    /** 字段 HTML 显示类型 */
    String HTML_INPUT = "input";
    String HTML_TEXTAREA = "textarea";
    String HTML_SELECT = "select";
    String HTML_RADIO = "radio";
    String HTML_CHECKBOX = "checkbox";
    String HTML_DATETIME = "datetime";
    String HTML_IMAGE_UPLOAD = "imageUpload";
    String HTML_FILE_UPLOAD = "fileUpload";
    String HTML_EDITOR = "editor";

    /** 查询类型 */
    String QUERY_EQ = "EQ";
    String QUERY_NE = "NE";
    String QUERY_GT = "GT";
    String QUERY_GTE = "GTE";
    String QUERY_LT = "LT";
    String QUERY_LTE = "LTE";
    String QUERY_BETWEEN = "BETWEEN";
    String QUERY_LIKE = "LIKE";

    /** 数据库文本列类型 */
    List<String> COLUMN_TYPE_STR = List.of("char", "varchar", "nvarchar", "text", "tinytext", "mediumtext", "longtext", "enum", "set");
    List<String> COLUMN_TYPE_TIME = List.of("datetime", "timestamp");
    List<String> COLUMN_TYPE_NUMBER = List.of("tinyint", "smallint", "mediumint", "int", "integer", "bigint", "float", "double", "decimal");

    /** 基类字段（生成实体时排除） */
    List<String> BASE_ENTITY_FIELDS = List.of("createBy", "createTime", "updateBy", "updateTime", "remark");
    List<String> BASE_ENTITY_COLUMNS = List.of("create_by", "create_time", "update_by", "update_time", "remark");

    /** 不需要生成的列（主键、逻辑删除、审计字段等由模板固定处理） */
    List<String> EXCLUDE_COLUMNS = List.of("del_flag", "create_by", "create_time", "update_by", "update_time");

    /** 自动移除的字段前缀（查询条件前缀） */
    String[] AUTO_REMOVE_PREFIX = {"is", "has"};
}