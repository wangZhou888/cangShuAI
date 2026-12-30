package com.cangshu.system.service;

import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.system.domain.SysNotice;
import com.mybatisflex.core.paginate.Page;

import java.util.List;

/**
 * 通知公告业务接口。
 */
public interface ISysNoticeService {

    Page<SysNotice> selectNoticePage(SysNotice notice, PageQuery pageQuery);

    List<SysNotice> selectNoticeList(SysNotice notice);

    SysNotice selectNoticeById(Long noticeId);

    boolean insertNotice(SysNotice notice);

    boolean updateNotice(SysNotice notice);

    boolean deleteNoticeByIds(Long[] noticeIds);
}