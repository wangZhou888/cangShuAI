package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.system.domain.SysNotice;
import com.cangshu.system.service.ISysNoticeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 通知公告管理。
 */
@Tag(name = "通知公告", description = "通知公告的发布、修改与查询")
@RestController
@RequestMapping("/system/notice")
public class SysNoticeController extends BaseController {

    @Autowired
    private ISysNoticeService noticeService;

    @PreAuthorize("@ss.hasPermi('system:notice:list')")
    @Operation(summary = "分页查询公告列表")
    @GetMapping("/list")
    public R<TableData<SysNotice>> list(SysNotice notice) {
        return R.ok(toTable(noticeService.selectNoticePage(notice, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:notice:query')")
    @Operation(summary = "获取公告详情")
    @GetMapping("/{noticeId}")
    public R<SysNotice> getInfo(@Parameter(description = "公告ID") @PathVariable Long noticeId) {
        return R.ok(noticeService.selectNoticeById(noticeId));
    }

    @PreAuthorize("@ss.hasPermi('system:notice:add')")
    @Log(title = "通知公告", businessType = BusinessType.INSERT)
    @Operation(summary = "新增公告")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysNotice notice) {
        return R.by(noticeService.insertNotice(notice));
    }

    @PreAuthorize("@ss.hasPermi('system:notice:edit')")
    @Log(title = "通知公告", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改公告")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysNotice notice) {
        return R.by(noticeService.updateNotice(notice));
    }

    @PreAuthorize("@ss.hasPermi('system:notice:remove')")
    @Log(title = "通知公告", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除公告")
    @DeleteMapping("/{noticeIds}")
    public R<Void> remove(@Parameter(description = "公告ID数组") @PathVariable Long[] noticeIds) {
        return R.by(noticeService.deleteNoticeByIds(noticeIds));
    }
}