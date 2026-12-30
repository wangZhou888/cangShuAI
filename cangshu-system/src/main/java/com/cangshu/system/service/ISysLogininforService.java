package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysLogininfor;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 登录日志业务接口。
 */
public interface ISysLogininforService {

    boolean insertLogininfor(SysLogininfor logininfor);

    Page<SysLogininfor> selectLogininforPage(SysLogininfor logininfor, PageQuery pageQuery);

    /** 全量查询（导出用） */
    List<SysLogininfor> selectLogininforList(SysLogininfor logininfor);

    boolean deleteLogininforByIds(Long[] infoIds);

    void cleanLogininfor();
}