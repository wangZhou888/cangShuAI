package com.cangshu.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Excel 导入导出字段注解。
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Excel {

    /** 表头名称（导入时按此匹配列） */
    String name();

    /** 导出排序（越小越靠前） */
    int sort() default Integer.MAX_VALUE;

    /** 日期格式（dateFormat 支持 java.time 与 java.util.Date） */
    String dateFormat() default "";

    /** 值转换表达式，如 "0=正常,1=停用" */
    String readConverterExp() default "";

    /** 值分隔符（多值字段） */
    String separator() default ",";

    /** 字典类型（导出时按字典翻译，导入时按字典反向解析） */
    String dictType() default "";

    /** 单元格类型 */
    ColumnType cellType() default ColumnType.STRING;

    /** 字段类型（导出/导入均生效） */
    Type type() default Type.ALL;

    /** 列宽 */
    int width() default 16;

    /** 导入时是否必填 */
    boolean required() default false;

    enum ColumnType {
        /** 数值单元格 */
        NUMERIC,
        /** 文本单元格 */
        STRING,
        /** 图片单元格 */
        IMAGE
    }

    enum Type {
        /** 导入和导出均生效 */
        ALL,
        /** 仅导出生效 */
        EXPORT
    }
}