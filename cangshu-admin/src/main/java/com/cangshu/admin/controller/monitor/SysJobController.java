package com.cangshu.admin.controller.monitor;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.quartz.domain.SysJob;
import com.cangshu.quartz.service.ISysJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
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
 * 定时任务管理。
 */
@Tag(name = "定时任务", description = "Quartz 定时任务的增删改查、启停与立即执行")
@RestController
@RequestMapping("/monitor/job")
public class SysJobController extends BaseController {

    @Autowired
    private ISysJobService jobService;

    @PreAuthorize("@ss.hasPermi('monitor:job:list')")
    @Operation(summary = "分页查询定时任务列表")
    @GetMapping("/list")
    public R<TableData<SysJob>> list(SysJob job) {
        return R.ok(toTable(jobService.selectJobPage(job, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:export')")
    @Log(title = "定时任务", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出定时任务数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysJob job) {
        ExcelUtil<SysJob> util = new ExcelUtil<>(SysJob.class);
        util.exportExcel(response, jobService.selectJobList(job), "定时任务");
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:query')")
    @Operation(summary = "获取定时任务详情")
    @GetMapping("/{jobId}")
    public R<SysJob> getInfo(@Parameter(description = "任务ID") @PathVariable Long jobId) {
        return R.ok(jobService.selectJobById(jobId));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:add')")
    @Log(title = "定时任务", businessType = BusinessType.INSERT)
    @Operation(summary = "新增定时任务")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysJob job) {
        return R.by(jobService.insertJob(job));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:edit')")
    @Log(title = "定时任务", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改定时任务")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysJob job) {
        return R.by(jobService.updateJob(job));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:changeStatus')")
    @Log(title = "定时任务", businessType = BusinessType.UPDATE)
    @Operation(summary = "启停定时任务", description = "暂停/恢复任务调度")
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@RequestBody SysJob job) {
        return R.by(jobService.changeStatus(job));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:changeStatus')")
    @Log(title = "定时任务", businessType = BusinessType.UPDATE)
    @Operation(summary = "立即执行一次任务")
    @PutMapping("/run")
    public R<Void> run(@RequestBody SysJob job) {
        return R.by(jobService.run(job));
    }

    @PreAuthorize("@ss.hasPermi('monitor:job:remove')")
    @Log(title = "定时任务", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除定时任务")
    @DeleteMapping("/{jobIds}")
    public R<Void> remove(@Parameter(description = "任务ID数组") @PathVariable Long[] jobIds) {
        return R.by(jobService.deleteJobByIds(jobIds));
    }
}