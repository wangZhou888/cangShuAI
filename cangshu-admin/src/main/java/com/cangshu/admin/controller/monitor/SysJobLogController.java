package com.cangshu.admin.controller.monitor;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.quartz.domain.SysJobLog;
import com.cangshu.quartz.service.ISysJobLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 定时任务日志。
 */
@Tag(name = "调度日志", description = "定时任务执行日志的查询、导出、删除与清空")
@RestController
@RequestMapping("/monitor/jobLog")
public class SysJobLogController extends BaseController {

    @Autowired
    private ISysJobLogService jobLogService;

    @PreAuthorize("@ss.hasPermi('monitor:job:list')")
    @Operation(summary = "分页查询调度日志列表")
    @GetMapping("/list")
    public R<TableData<SysJobLog>> list(SysJobLog jobLog) {
        return R.ok(toTable(jobLogService.selectJobLogPage(jobLog, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:export')")
    @Log(title = "调度日志", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出调度日志数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysJobLog jobLog) {
        ExcelUtil<SysJobLog> util = new ExcelUtil<>(SysJobLog.class);
        util.exportExcel(response, jobLogService.selectJobLogList(jobLog), "调度日志");
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:query')")
    @Operation(summary = "获取调度日志详情")
    @GetMapping("/{jobLogId}")
    public R<SysJobLog> getInfo(@Parameter(description = "日志ID") @PathVariable Long jobLogId) {
        return R.ok(jobLogService.selectJobLogById(jobLogId));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:remove')")
    @Operation(summary = "批量删除调度日志")
    @DeleteMapping("/{jobLogIds}")
    public R<Void> remove(@Parameter(description = "日志ID数组") @PathVariable Long[] jobLogIds) {
        return R.by(jobLogService.deleteJobLogByIds(jobLogIds));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:remove')")
    @Log(title = "调度日志", businessType = BusinessType.CLEAN)
    @Operation(summary = "清空调度日志", description = "删除全部任务执行日志")
    @DeleteMapping("/clean")
    public R<Void> clean() {
        jobLogService.cleanJobLog();
        return R.ok();
    }
}