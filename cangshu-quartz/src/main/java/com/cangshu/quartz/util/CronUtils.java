package com.cangshu.quartz.util;

import org.quartz.CronExpression;

import java.text.ParseException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * cron 表达式工具。
 */
public final class CronUtils {

    private CronUtils() {
    }

    /** 表达式是否有效 */
    public static boolean isValid(String cronExpression) {
        return CronExpression.isValidExpression(cronExpression);
    }

    /** 无效原因（有效返回 null） */
    public static String getInvalidMessage(String cronExpression) {
        try {
            new CronExpression(cronExpression);
            return null;
        } catch (ParseException pe) {
            return pe.getMessage();
        }
    }

    /** 默认表达式：每天 1 点 */
    public static String getCronExpression() {
        return "0 0 1 * * ?";
    }

    /** 每小时 */
    public static String getCronExpressionHourly() {
        return "0 0 */1 * * ?";
    }

    /** 每分钟 */
    public static String getCronExpressionMinute() {
        return "0 */1 * * * ?";
    }

    /** 最近 10 次触发时间 */
    public static List<String> getRecentTriggerTime(String cronExpression) {
        List<String> list = new ArrayList<>();
        try {
            CronExpression cron = new CronExpression(cronExpression);
            Date next = new Date();
            for (int i = 0; i < 10; i++) {
                next = cron.getNextValidTimeAfter(next);
                if (next == null) {
                    break;
                }
                list.add(LocalDateTime.ofInstant(next.toInstant(), ZoneId.systemDefault()).toString());
            }
        } catch (ParseException e) {
            return list;
        }
        return list;
    }
}