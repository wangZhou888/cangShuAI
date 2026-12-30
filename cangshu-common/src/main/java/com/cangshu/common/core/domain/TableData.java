package com.cangshu.common.core.domain;

import io.swagger.v3.oas.annotations.media.Schema;

import java.io.Serializable;
import java.util.List;

/**
 * 分页 / 列表响应体（JDK 25 record）。
 * 序列化为 { "code": 200, "msg": "查询成功", "total": 100, "rows": [...] }
 */
@Schema(description = "分页/列表响应体")
public record TableData<T>(
        @Schema(description = "状态码") int code,
        @Schema(description = "提示信息") String msg,
        @Schema(description = "总记录数") int total,
        @Schema(description = "数据列表") List<T> rows) implements Serializable {

    public static <T> TableData<T> of(List<T> rows, long total) {
        return new TableData<>(R.SUCCESS, "查询成功", (int) Math.min(total, Integer.MAX_VALUE), rows);
    }

    public static <T> TableData<T> of(List<T> rows) {
        return of(rows, rows == null ? 0 : rows.size());
    }
}