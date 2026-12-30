package com.cangshu.common.core.domain;

import com.mybatisflex.core.query.QueryColumn;

/**
 * 表列枚举契约：各表的列枚举实现本接口，把 MyBatis-Flex 生成的 QueryColumn
 * 收敛为可枚举、可校验的类型安全入口，杜绝列名字符串散落与前端裸传排序列。
 * <p>
 * 用法（以 ai_api_key 为例）：
 * <pre>{@code
 * public enum AiApiKeyColumn implements TableColumn {
 *     ID(AiApiKeyTableDef.AI_API_KEY.ID), STATUS(AiApiKeyTableDef.AI_API_KEY.STATUS);
 *     private final QueryColumn ref;
 *     AiApiKeyColumn(QueryColumn ref) { this.ref = ref; }
 *     @Override public QueryColumn ref() { return ref; }
 * }
 * }</pre>
 */
public interface TableColumn {

    /** 对应的 MyBatis-Flex 列引用（来自生成的 TableDef） */
    QueryColumn ref();

    /** 数据库列名（下划线形式，如 bind_model_id） */
    default String column() {
        return ref().getName();
    }

    /** Java 属性名（驼峰形式，如 bindModelId），供前端交互/Excel 场景使用 */
    default String field() {
        String column = column();
        StringBuilder field = new StringBuilder(column.length());
        boolean upperNext = false;
        for (int i = 0; i < column.length(); i++) {
            char ch = column.charAt(i);
            if (ch == '_') {
                upperNext = true;
                continue;
            }
            field.append(upperNext ? Character.toUpperCase(ch) : ch);
            upperNext = false;
        }
        return field.toString();
    }
}
