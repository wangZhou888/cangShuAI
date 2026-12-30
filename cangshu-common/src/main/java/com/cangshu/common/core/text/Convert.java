package com.cangshu.common.core.text;

import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.DateUtils;
import com.cangshu.common.utils.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;

/**
 * 类型转换器。
 */
public class Convert {

    public static String toStr(Object value) {
        return toStr(value, null);
    }

    public static String toStr(Object value, String defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        String str = value.toString().trim();
        return str.isEmpty() ? defaultValue : str;
    }

    public static Integer toInt(Object value) {
        return toInt(value, null);
    }

    public static Integer toInt(Object value, Integer defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Integer i) {
            return i;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        String str = value.toString().trim();
        if (str.isEmpty() || "null".equalsIgnoreCase(str)) {
            return defaultValue;
        }
        try {
            return Integer.valueOf(str);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static Long toLong(Object value) {
        return toLong(value, null);
    }

    public static Long toLong(Object value, Long defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Long l) {
            return l;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        String str = value.toString().trim();
        if (str.isEmpty() || "null".equalsIgnoreCase(str)) {
            return defaultValue;
        }
        try {
            return Long.valueOf(str);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static Double toDouble(Object value, Double defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        String str = value.toString().trim();
        try {
            return Double.valueOf(str);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static BigDecimal toBigDecimal(Object value, BigDecimal defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof BigDecimal bd) {
            return bd;
        }
        if (value instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        try {
            return new BigDecimal(value.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    public static Boolean toBool(Object value, Boolean defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        String str = value.toString().trim();
        if (str.isEmpty()) {
            return defaultValue;
        }
        return switch (str.toLowerCase()) {
            case "true", "1", "y", "yes", "是", "正常" -> Boolean.TRUE;
            case "false", "0", "n", "no", "否", "停用" -> Boolean.FALSE;
            default -> defaultValue;
        };
    }

    public static <E extends Enum<E>> E toEnum(Class<E> clazz, Object value, E defaultValue) {
        if (value == null) {
            return defaultValue;
        }
        try {
            return Enum.valueOf(clazz, value.toString().trim());
        } catch (IllegalArgumentException e) {
            return defaultValue;
        }
    }

    /**
     * 按目标类型转换 Excel 单元格文本（导入用）。
     *
     * @param raw        原始文本
     * @param targetType 目标 Java 类型
     * @param dateFormat 日期格式（可为空）
     */
    public static Object convertByType(String raw, Class<?> targetType, String dateFormat) {
        if (StringUtils.isBlank(raw)) {
            return null;
        }
        String value = raw.trim();
        if (targetType == String.class) {
            return value;
        }
        if (targetType == Integer.class || targetType == int.class) {
            return parseNumber(value, Integer::valueOf);
        }
        if (targetType == Long.class || targetType == long.class) {
            return parseNumber(value, Long::valueOf);
        }
        if (targetType == Double.class || targetType == double.class) {
            return parseNumber(value, Double::valueOf);
        }
        if (targetType == Float.class || targetType == float.class) {
            return parseNumber(value, Float::valueOf);
        }
        if (targetType == Short.class || targetType == short.class) {
            return parseNumber(value, Short::valueOf);
        }
        if (targetType == Byte.class || targetType == byte.class) {
            return parseNumber(value, Byte::valueOf);
        }
        if (targetType == BigDecimal.class) {
            try {
                return new BigDecimal(value);
            } catch (NumberFormatException e) {
                throw new ServiceException("数字格式错误：" + value);
            }
        }
        if (targetType == Boolean.class || targetType == boolean.class) {
            return toBool(value, null);
        }
        if (targetType == LocalDateTime.class) {
            LocalDateTime dateTime = StringUtils.isNotBlank(dateFormat)
                    ? DateUtils.parse(value, dateFormat)
                    : DateUtils.parse(value);
            if (dateTime == null) {
                throw new ServiceException("日期格式错误：" + value);
            }
            return dateTime;
        }
        if (targetType == LocalDate.class) {
            LocalDate date = DateUtils.parseDate(value);
            if (date == null) {
                throw new ServiceException("日期格式错误：" + value);
            }
            return date;
        }
        if (targetType == Date.class) {
            return DateUtils.toDate(DateUtils.parse(value));
        }
        throw new ServiceException("不支持的字段类型：" + targetType.getSimpleName());
    }

    private static <N extends Number> N parseNumber(String value, java.util.function.Function<String, N> parser) {
        try {
            return parser.apply(value);
        } catch (NumberFormatException e) {
            throw new ServiceException("数字格式错误：" + value);
        }
    }

    /**
     * 值 -> 标签（导出方向）。
     * expr 形如 "0=正常,1=停用"；未匹配时原样返回。
     */
    public static String toConverterExp(String value, String converterExp, String separator) {
        if (StringUtils.isBlank(value) || StringUtils.isBlank(converterExp)) {
            return value;
        }
        for (String item : splitExp(converterExp, separator)) {
            String[] kv = item.split("=", 2);
            if (kv.length == 2 && kv[0].trim().equals(value)) {
                return kv[1].trim();
            }
        }
        return value;
    }

    /**
     * 标签 -> 值（导入方向）。
     * 命中标签返回对应值；也兼容直接填写原始值的情况。
     */
    public static String fromConverterExp(String label, String converterExp, String separator) {
        if (StringUtils.isBlank(label) || StringUtils.isBlank(converterExp)) {
            return label;
        }
        for (String item : splitExp(converterExp, separator)) {
            String[] kv = item.split("=", 2);
            if (kv.length == 2 && kv[1].trim().equals(label)) {
                return kv[0].trim();
            }
        }
        return label;
    }

    private static String[] splitExp(String converterExp, String separator) {
        String actualSeparator = StringUtils.isBlank(separator) ? "," : separator;
        return converterExp.split(java.util.regex.Pattern.quote(actualSeparator));
    }
}