package com.cangshu.common.core.domain;

import com.cangshu.common.utils.StringUtils;
import com.mybatisflex.core.paginate.Page;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;

/**
 * 分页请求参数：?pageNum=1&pageSize=10&orderByColumn=createTime&isAsc=desc
 */
@Setter
@Getter
public class PageQuery implements Serializable {

    private static final int MAX_PAGE_SIZE = 500;

    private int pageNum = 1;
    private int pageSize = 10;
    private String orderByColumn;
    private String isAsc = "asc";

    public static PageQuery of(HttpServletRequest request) {
        PageQuery query = new PageQuery();
        query.setPageNum(parseInt(request.getParameter("pageNum"), 1));
        query.setPageSize(parseInt(request.getParameter("pageSize"), 10));
        query.setOrderByColumn(request.getParameter("orderByColumn"));
        query.setIsAsc(request.getParameter("isAsc"));
        return query;
    }

    private static int parseInt(String value, int defaultValue) {
        if (StringUtils.isBlank(value)) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** 构造 MyBatis-Flex 分页对象 */
    public <T> Page<T> page() {
        int num = Math.max(pageNum, 1);
        int size = Math.clamp(pageSize, 1, MAX_PAGE_SIZE);
        return Page.of(num, size);
    }

    /**
     * 用户指定排序列转数据库列名（camelCase -> snake_case）。
     * 仅允许字母/数字/下划线，防止 SQL 注入。
     */
    public String orderColumn() {
        if (StringUtils.isBlank(orderByColumn) || !orderByColumn.matches("[A-Za-z0-9_]+")) {
            return null;
        }
        return StringUtils.camelToUnderline(orderByColumn);
    }

    public boolean asc() {
        return isAsc == null || !"desc".equalsIgnoreCase(isAsc.trim());
    }

}