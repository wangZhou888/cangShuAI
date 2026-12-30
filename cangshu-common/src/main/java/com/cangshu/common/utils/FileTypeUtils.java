package com.cangshu.common.utils;

import java.io.File;

/**
 * 文件类型工具。
 */
public class FileTypeUtils {

    /** 获取文件扩展名（小写，不含点） */
    public static String getExtension(File file) {
        return getExtension(file.getName());
    }

    public static String getExtension(String fileName) {
        if (StringUtils.isBlank(fileName)) {
            return StringUtils.EMPTY;
        }
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return StringUtils.EMPTY;
        }
        return fileName.substring(dot + 1).toLowerCase();
    }
}