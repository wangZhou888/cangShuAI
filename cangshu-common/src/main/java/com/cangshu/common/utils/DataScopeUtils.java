package com.cangshu.common.utils;

import com.cangshu.common.core.domain.BaseEntity;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryCondition;

import java.util.List;

/**
 * 数据权限条件构造：把 {@link com.cangshu.common.annotation.DataScope} 切面写入实体的
 * 部门范围 / 仅本人标记，转换为 MyBatis-Flex 条件（IN 参数化，天然防注入）。
 */
public final class DataScopeUtils {

    private DataScopeUtils() {
    }

    /**
     * 构造数据权限条件。
     *
     * @param deptColumn 部门的查询列（如 SysUserTableDef.SYS_USER.DEPT_ID）
     * @param userColumn 用户的查询列（如 SysUserTableDef.SYS_USER.USER_ID）
     * @param entity     携带数据范围信息的查询实体
     * @return null 表示无限制；否则为 dept in (...) OR user_id = 当前用户 的组合条件
     */
    public static QueryCondition build(QueryColumn deptColumn, QueryColumn userColumn, BaseEntity entity) {
        QueryCondition deptCondition = deptCondition(deptColumn, entity.getDataScopeDeptIds());
        QueryCondition selfCondition = entity.isSelfScope() ? userColumn.eq(SecurityUtils.getUserId()) : null;
        if (deptCondition != null && selfCondition != null) {
            return deptCondition.or(selfCondition);
        }
        return deptCondition != null ? deptCondition : selfCondition;
    }

    /**
     * 部门范围条件：null 表示无限制；空集合表示未授权任何部门（恒假，dept_id = 0）。
     */
    public static QueryCondition deptCondition(QueryColumn deptColumn, List<Long> deptIds) {
        if (deptIds == null) {
            return null;
        }
        return deptIds.isEmpty() ? deptColumn.eq(0L) : deptColumn.in(deptIds);
    }

    /**
     * 应用于子查询场景：角色列表的数据范围需要穿透 用户->部门 关系，
     * 这里返回部门过滤的子查询条件（user_id 场景由调用方自行处理）。
     */
    public static QueryCondition deptInCondition(QueryColumn deptColumn, BaseEntity entity) {
        return deptCondition(deptColumn, entity.getDataScopeDeptIds());
    }
}