package com.cangshu.common.utils;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Date;

/**
 * 时间工具：统一使用 java.time（LocalDateTime / LocalDate）。
 */
public class DateUtils extends org.apache.commons.lang3.time.DateUtils {

    public static final String YYYY = "yyyy";
    public static final String YYYY_MM = "yyyy-MM";
    public static final String YYYY_MM_DD = "yyyy-MM-dd";
    public static final String YYYY_MM_DD_HH_MM = "yyyy-MM-dd HH:mm";
    public static final String YYYY_MM_DD_HH_MM_SS = "yyyy-MM-dd HH:mm:ss";

    private static final DateTimeFormatter DATE_TIME_FORMATTER = DateTimeFormatter.ofPattern(YYYY_MM_DD_HH_MM_SS);
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern(YYYY_MM_DD);

    /** 当前时间 */
    public static LocalDateTime now() {
        return LocalDateTime.now();
    }

    /** 当前时间字符串（yyyy-MM-dd HH:mm:ss） */
    public static String nowDateTime() {
        return format(now());
    }

    /** 当前日期字符串（yyyy-MM-dd） */
    public static String nowDate() {
        return LocalDate.now().format(DATE_FORMATTER);
    }

    public static String format(LocalDateTime value) {
        return value == null ? null : value.format(DATE_TIME_FORMATTER);
    }

    public static String format(LocalDateTime value, String pattern) {
        return value == null ? null : value.format(DateTimeFormatter.ofPattern(pattern));
    }

    public static String format(LocalDate value) {
        return value == null ? null : value.format(DATE_FORMATTER);
    }

    /** 解析 yyyy-MM-dd HH:mm:ss、yyyy-MM-dd HH:mm、yyyy-MM-dd、ISO 格式 */
    public static LocalDateTime parse(String text) {
        if (StringUtils.isBlank(text)) {
            return null;
        }
        String value = text.trim();
        for (String pattern : new String[]{YYYY_MM_DD_HH_MM_SS, YYYY_MM_DD_HH_MM, YYYY_MM_DD}) {
            try {
                if (YYYY_MM_DD.equals(pattern)) {
                    return LocalDate.parse(value, DateTimeFormatter.ofPattern(pattern)).atStartOfDay();
                }
                return LocalDateTime.parse(value, DateTimeFormatter.ofPattern(pattern));
            } catch (DateTimeParseException ignored) {
                // 尝试下一种格式
            }
        }
        try {
            return LocalDateTime.parse(value);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    public static LocalDateTime parse(String text, String pattern) {
        return StringUtils.isBlank(text) ? null : LocalDateTime.parse(text.trim(), DateTimeFormatter.ofPattern(pattern));
    }

    public static LocalDate parseDate(String text) {
        LocalDateTime dateTime = parse(text);
        return dateTime == null ? null : dateTime.toLocalDate();
    }

    public static Date toDate(LocalDateTime value) {
        return value == null ? null : Date.from(value.atZone(ZoneId.systemDefault()).toInstant());
    }

    public static LocalDateTime toLocalDateTime(Date date) {
        return date == null ? null : LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    public static Date toDate(Instant instant) {
        return Date.from(instant);
    }

    public static long currentMillis() {
        return System.currentTimeMillis();
    }
}