package com.cangshu.system.service.impl;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.QueryUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.domain.SysNotice;
import com.cangshu.system.domain.table.SysNoticeTableDef;
import com.cangshu.system.mapper.SysNoticeMapper;
import com.cangshu.system.service.ISysNoticeService;
import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 通知公告业务实现。
 */
@Service
public class SysNoticeServiceImpl implements ISysNoticeService {

    @Autowired
    private SysNoticeMapper noticeMapper;

    @Override
    public Page<SysNotice> selectNoticePage(SysNotice notice, PageQuery pageQuery) {
        QueryWrapper query = buildQuery(notice);
        QueryUtils.applyOrderBy(query, pageQuery, SysNoticeTableDef.SYS_NOTICE.NOTICE_ID, false);
        return noticeMapper.paginate(pageQuery.page(), query);
    }

    @Override
    public List<SysNotice> selectNoticeList(SysNotice notice) {
        QueryWrapper query = buildQuery(notice);
        query.orderBy(SysNoticeTableDef.SYS_NOTICE.NOTICE_ID, false);
        return noticeMapper.selectListByQuery(query);
    }

    @Override
    public SysNotice selectNoticeById(Long noticeId) {
        return noticeMapper.selectOneById(noticeId);
    }

    @Override
    public boolean insertNotice(SysNotice notice) {
        AuditUtils.fillCreate(notice);
        return noticeMapper.insertSelective(notice) > 0;
    }

    @Override
    public boolean updateNotice(SysNotice notice) {
        AuditUtils.fillUpdate(notice);
        return noticeMapper.update(notice, true) > 0;
    }

    @Override
    public boolean deleteNoticeByIds(Long[] noticeIds) {
        noticeMapper.deleteBatchByIds(java.util.Arrays.asList(noticeIds));
        return true;
    }

    private QueryWrapper buildQuery(SysNotice notice) {
        SysNoticeTableDef table = SysNoticeTableDef.SYS_NOTICE;
        QueryWrapper query = QueryWrapper.create()
                .where(table.NOTICE_TITLE.like(notice.getNoticeTitle()).when(StringUtils.isNotBlank(notice.getNoticeTitle())))
                .and(table.NOTICE_TYPE.eq(notice.getNoticeType()).when(StringUtils.isNotBlank(notice.getNoticeType())))
                .and(table.CREATE_BY.like(notice.getCreateBy()).when(StringUtils.isNotBlank(notice.getCreateBy())))
                .and(table.STATUS.eq(notice.getStatus()).when(StringUtils.isNotBlank(notice.getStatus())));
        QueryUtils.applyDateRange(query, table.CREATE_TIME, notice.getParams());
        return query;
    }
}