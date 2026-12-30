package com.cangshu.system.service.impl;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysLogininfor;
import com.cangshu.system.domain.table.SysLogininforTableDef;
import com.cangshu.system.mapper.SysLogininforMapper;
import com.cangshu.system.service.ISysLogininforService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 登录日志业务实现。
 */
@Service
public class SysLogininforServiceImpl implements ISysLogininforService {

    @Autowired
    private SysLogininforMapper logininforMapper;

    @Override
    public boolean insertLogininfor(SysLogininfor logininfor) {
        return logininforMapper.insertSelective(logininfor) > 0;
    }

    @Override
    public Page<SysLogininfor> selectLogininforPage(SysLogininfor logininfor, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(logininfor);
        QueryUtils.applyOrderBy(query, pageQuery, SysLogininforTableDef.SYS_LOGININFOR.INFO_ID, false);
        return logininforMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysLogininfor> selectLogininforList(SysLogininfor logininfor) {
        QueryWrapper query = buildQuery(logininfor);
        query.orderBy(SysLogininforTableDef.SYS_LOGININFOR.INFO_ID, false);
        return logininforMapper.selectListByQuery(query);
    }

    @Override
    public boolean deleteLogininforByIds(Long[] infoIds) {
        logininforMapper.deleteBatchByIds(java.util.Arrays.asList(infoIds));
        return true;
    }

    @Override
    public void cleanLogininfor() {
        logininforMapper.deleteByQuery(QueryWrapper.create().where("1 = 1"));
    }

    private QueryWrapper buildQuery(SysLogininfor logininfor) {
        SysLogininforTableDef table = SysLogininforTableDef.SYS_LOGININFOR;
        QueryWrapper query = QueryWrapper.create()
                .where(table.USER_NAME.like(logininfor.getUserName()).when(StringUtils.isNotBlank(logininfor.getUserName())))
                .and(table.IPADDR.like(logininfor.getIpaddr()).when(StringUtils.isNotBlank(logininfor.getIpaddr())))
                .and(table.STATUS.eq(logininfor.getStatus()).when(StringUtils.isNotBlank(logininfor.getStatus())));
        QueryUtils.applyDateRange(query, table.LOGIN_TIME, logininfor.getParams());
        return query;
    }
}