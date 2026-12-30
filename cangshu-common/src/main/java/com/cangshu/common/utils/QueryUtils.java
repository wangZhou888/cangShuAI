package com.cangshu.common.utils;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.TableColumn;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;

import java.util.Map;

/**
 * QueryWrapper 通用条件辅助。
 */
public final class QueryUtils {

    private QueryUtils() {
    }

    /**
     * 排序：请求中的 orderByColumn 优先，否则使用默认列。
     *
     * @deprecated 前端列名未经校验直接拼入 SQL，存在拼错 500 与列名注入风险；
     * 请改用 {@link #applyOrderBy} 白名单重载
     */
    @Deprecated
    public static void applyOrderBy(QueryWrapper query, PageQuery pageQuery, QueryColumn defaultColumn, boolean defaultAsc) {
        String column = pageQuery.orderColumn();
        if (column != null) {
            query.orderBy(new QueryColumn(column), pageQuery.asc());
        } else if (defaultColumn != null) {
            query.orderBy(defaultColumn, defaultAsc);
        }
    }

    /**
     * 排序（列枚举白名单版）：前端 orderByColumn 仅在枚举内解析（兼容
     * STATUS / status / bind_model_id / bindModelId 四种写法，大小写不敏感），
     * 非法/未传列名一律回退默认列，彻底消除列名注入与不存在的列导致 500。
     */
    public static <C extends Enum<C> & TableColumn> void applyOrderBy(QueryWrapper query, PageQuery pageQuery,
                                                                      Class<C> columnType, C defaultColumn,
                                                                      boolean defaultAsc) {
        C column = resolve(columnType, pageQuery.orderColumn());
        if (column != null) {
            query.orderBy(column.ref(), pageQuery.asc());
        } else if (defaultColumn != null) {
            query.orderBy(defaultColumn.ref(), defaultAsc);
        }
    }

    /** 按枚举名/列名/属性名解析列枚举，不在白名单内返回 null（空安全） */
    public static <C extends Enum<C> & TableColumn> C resolve(Class<C> columnType, String name) {
        if (StringUtils.isBlank(name)) {
            return null;
        }
        for (C column : columnType.getEnumConstants()) {
            if (column.name().equalsIgnoreCase(name)
                    || column.column().equalsIgnoreCase(name)
                    || column.field().equalsIgnoreCase(name)) {
                return column;
            }
        }
        return null;
    }

    /**
     * 时间范围条件：params.beginTime / params.endTime。
     * 字符串格式 yyyy-MM-dd 或 yyyy-MM-dd HH:mm:ss 均可。
     */
    public static void applyDateRange(QueryWrapper query, QueryColumn column, Map<String, Object> params) {
        if (params == null) {
            return;
        }
        Object begin = params.get("beginTime");
        if (begin != null && StringUtils.isNotBlank(begin.toString())) {
            query.and(column.ge(begin.toString()));
        }
        Object end = params.get("endTime");
        if (end != null && StringUtils.isNotBlank(end.toString())) {
            query.and(column.le(end.toString()));
        }
    }
}