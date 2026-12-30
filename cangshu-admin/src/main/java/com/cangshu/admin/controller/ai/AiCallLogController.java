package com.cangshu.admin.controller.ai;

import com.cangshu.ai.domain.AiCallLog;
import com.cangshu.ai.service.AiCallLogService;
import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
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

import java.util.List;

/**
 * AI接口调用日志Controller
 */
@Tag(name = "AI调用日志", description = "AI接口调用日志的查询、删除、清空与导出")
@RestController
@RequestMapping("/ai/calllog")
public class AiCallLogController extends BaseController {

    @Autowired
    private AiCallLogService aiCallLogService;

    @PreAuthorize("@ss.hasPermi('ai:calllog:list')")
    @Operation(summary = "分页查询调用日志列表")
    @GetMapping("/list")
    public R<TableData<AiCallLog>> list(AiCallLog entity) {
        return R.ok(toTable(aiCallLogService.selectAiCallLogPage(entity, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('ai:calllog:export')")
    @Log(title = "AI调用日志", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出调用日志数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, AiCallLog entity) {
        List<AiCallLog> list = aiCallLogService.selectAiCallLogList(entity);
        ExcelUtil<AiCallLog> util = new ExcelUtil<>(AiCallLog.class);
        util.exportExcel(response, list, "AI调用日志数据");
    }

    @PreAuthorize("@ss.hasPermi('ai:calllog:query')")
    @Operation(summary = "获取调用日志详情")
    @GetMapping("/{id}")
    public R<AiCallLog> getInfo(@Parameter(description = "日志ID") @PathVariable Long id) {
        return R.ok(aiCallLogService.selectAiCallLogById(id));
    }

    @PreAuthorize("@ss.hasPermi('ai:calllog:add')")
    @Log(title = "AI调用日志", businessType = BusinessType.INSERT)
    @Operation(summary = "新增调用日志")
    @PostMapping
    public R<Void> add(@Valid @RequestBody AiCallLog entity) {
        return R.by(aiCallLogService.insertAiCallLog(entity));
    }

    @PreAuthorize("@ss.hasPermi('ai:calllog:edit')")
    @Log(title = "AI调用日志", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改调用日志")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody AiCallLog entity) {
        return R.by(aiCallLogService.updateAiCallLog(entity));
    }

    @PreAuthorize("@ss.hasPermi('ai:calllog:remove')")
    @Log(title = "AI调用日志", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除调用日志")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@Parameter(description = "日志ID数组") @PathVariable Long[] ids) {
        return R.by(aiCallLogService.deleteAiCallLogByIds(ids));
    }

    @PreAuthorize("@ss.hasPermi('ai:calllog:remove')")
    @Log(title = "AI调用日志", businessType = BusinessType.CLEAN)
    @Operation(summary = "清空调用日志")
    @DeleteMapping("/clean")
    public R<Void> clean() {
        return R.by(aiCallLogService.cleanAiCallLog());
    }
}
