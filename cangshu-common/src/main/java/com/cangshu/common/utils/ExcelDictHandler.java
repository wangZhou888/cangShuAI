package com.cangshu.common.utils;

/**
 * Excel 字典翻译钩子：由业务侧（framework 配置类）注入实现，
 * 使通用模块无需依赖字典服务即可在导出/导入时翻译字典值。
 */
public interface ExcelDictHandler {

    /** 字典值 -> 字典标签（导出） */
    String toLabel(String dictType, String dictValue);

    /** 字典标签 -> 字典值（导入） */
    String toValue(String dictType, String dictLabel);
}