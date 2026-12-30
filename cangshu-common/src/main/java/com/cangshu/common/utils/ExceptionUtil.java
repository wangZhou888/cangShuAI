package com.cangshu.common.utils;

import java.io.PrintWriter;
import java.io.StringWriter;

/**
 * 异常工具。
 */
public class ExceptionUtil {

    /** 完整堆栈字符串（写入操作日志） */
    public static String getStackTraceAsString(Throwable throwable) {
        StringWriter stringWriter = new StringWriter();
        throwable.printStackTrace(new PrintWriter(stringWriter));
        return stringWriter.toString();
    }

    /** 根因消息 */
    public static String getRootErrorMessage(Throwable throwable) {
        Throwable cause = throwable;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause.getMessage();
    }
}