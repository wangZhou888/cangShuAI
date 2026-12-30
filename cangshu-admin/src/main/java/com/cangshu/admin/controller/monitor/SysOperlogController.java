package com.cangshu.admin.controller.monitor;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysOperLog;
import com.cangshu.system.service.ISysOperLogService;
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
 * 操作日志监控。
 */
@Tag(name = "操作日志", description = "系统操作记录的查询、导出、删除与清空")
@RestController
@RequestMapping("/monitor/operlog")
public class SysOperlogController extends BaseController {

    @Autowired
    private ISysOperLogService operLogService;

    @PreAuthorize("@ss.hasPermi('monitor:operlog:list')")
    @Operation(summary = "分页查询操作日志列表")
    @GetMapping("/list")
    public R<TableData<SysOperLog>> list(SysOperLog operLog) {
        return R.ok(toTable(operLogService.selectOperLogPage(operLog, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('monitor:operlog:export')")
    @Log(title = "操作日志", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出操作日志数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysOperLog operLog) {
        ExcelUtil<SysOperLog> util = new ExcelUtil<>(SysOperLog.class);
        util.exportExcel(response, operLogService.selectOperLogList(operLog), "操作日志");
    }

    @PreAuthorize("@ss.hasPermi('monitor:operlog:query')")
    @Operation(summary = "获取操作日志详情")
    @GetMapping("/{operId}")
    public R<SysOperLog> getInfo(@Parameter(description = "日志ID") @PathVariable Long operId) {
        return R.ok(operLogService.selectOperLogById(operId));
    }

    @PreAuthorize("@ss.hasPermi('monitor:operlog:remove')")
    @Operation(summary = "批量删除操作日志")
    @DeleteMapping("/{operIds}")
    public R<Void> remove(@Parameter(description = "日志ID数组") @PathVariable Long[] operIds) {
        return R.by(operLogService.deleteOperLogByIds(operIds));
    }

    @PreAuthorize("@ss.hasPermi('monitor:operlog:remove')")
    @Log(title = "操作日志", businessType = BusinessType.CLEAN)
    @Operation(summary = "清空操作日志", description = "删除全部操作记录")
    @DeleteMapping("/clean")
    public R<Void> clean() {
        operLogService.cleanOperLog();
        return R.ok();
    }
}