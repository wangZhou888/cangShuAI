package com.cangshu.common.core.controller;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.ServletUtils;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryColumn;
import com.mybatisflex.core.query.QueryWrapper;

import java.util.List;
import java.util.Objects;

/**
 * Web 层通用基类。
 */
public class BaseController {

    protected LoginUser getLoginUser() {
        return SecurityUtils.getLoginUser();
    }

    protected Long getUserId() {
        return SecurityUtils.getUserId();
    }

    protected Long getDeptId() {
        return SecurityUtils.getDeptId();
    }

    protected String getUsername() {
        return SecurityUtils.getUsername();
    }

    /** 解析分页参数（pageNum / pageSize / orderByColumn / isAsc） */
    protected PageQuery pageQuery() {
        return PageQuery.of(Objects.requireNonNull(ServletUtils.getRequest()));
    }

    protected <T> TableData<T> toTable(List<T> rows) {
        return TableData.of(rows);
    }

    protected <T> TableData<T> toTable(Page<T> page) {
        return TableData.of(page.getRecords(), page.getTotalRow());
    }

    /**
     * 应用排序：优先使用请求中的排序列，否则使用默认排序列。
     */
    protected void applyOrderBy(QueryWrapper query, PageQuery pageQuery, QueryColumn defaultColumn, boolean defaultAsc) {
        QueryUtils.applyOrderBy(query, pageQuery, defaultColumn, defaultAsc);
    }
}