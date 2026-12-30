package com.cangshu.common.core.domain;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;

/**
 * 统一响应体（JDK 25 record）。
 * 序列化为 { "code": 200, "msg": "操作成功", "data": ... }
 */
@Schema(description = "统一响应体")
public record R<T>(
        @Schema(description = "状态码，200 表示成功") int code,
        @Schema(description = "提示信息") String msg,
        @Schema(description = "响应数据") T data) implements Serializable {

    public static final int SUCCESS = 200;
    public static final int WARN = 601;
    public static final int UNAUTHORIZED = 401;
    public static final int FORBIDDEN = 403;
    public static final int FAIL = 500;

    public static <T> R<T> ok() {
        return new R<>(SUCCESS, "操作成功", null);
    }

    public static <T> R<T> ok(T data) {
        return new R<>(SUCCESS, "操作成功", data);
    }

    public static <T> R<T> ok(String msg, T data) {
        return new R<>(SUCCESS, msg, data);
    }

    public static <T> R<T> fail() {
        return new R<>(FAIL, "操作失败", null);
    }

    public static <T> R<T> fail(String msg) {
        return new R<>(FAIL, msg, null);
    }

    public static <T> R<T> fail(int code, String msg) {
        return new R<>(code, msg, null);
    }

    public static <T> R<T> warn(String msg) {
        return new R<>(WARN, msg, null);
    }

    /** 按影响行数返回成功/失败 */
    public static <T> R<T> by(int rows) {
        return rows > 0 ? ok() : fail();
    }

    public static <T> R<T> by(boolean flag) {
        return flag ? ok() : fail();
    }
}