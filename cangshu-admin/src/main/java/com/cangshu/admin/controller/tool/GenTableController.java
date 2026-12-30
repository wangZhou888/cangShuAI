package com.cangshu.admin.controller.tool;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.generator.domain.GenTable;
import com.cangshu.generator.service.IGenTableService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Map;

/**
 * 代码生成。
 */
@Tag(name = "代码生成", description = "根据数据库表导入配置并生成前后端代码")
@RestController
@RequestMapping("/tool/gen")
public class GenTableController extends BaseController {

    @Autowired
    private IGenTableService genTableService;

    @PreAuthorize("@ss.hasPermi('tool:gen:list')")
    @Operation(summary = "分页查询已导入的生成表列表")
    @GetMapping("/list")
    public R<TableData<GenTable>> list(GenTable genTable) {
        return R.ok(toTable(genTableService.selectGenTablePage(genTable, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:list')")
    @Operation(summary = "分页查询数据库表列表", description = "尚未导入的数据库表")
    @GetMapping("/db/list")
    public R<TableData<GenTable>> dbList(GenTable genTable) {
        return R.ok(toTable(genTableService.selectDbTablePage(genTable, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:query')")
    @Operation(summary = "获取生成表详情")
    @GetMapping("/{tableId}")
    public R<GenTable> getInfo(@Parameter(description = "表ID") @PathVariable Long tableId) {
        return R.ok(genTableService.selectGenTableById(tableId));
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:import')")
    @Log(title = "代码生成", businessType = BusinessType.IMPORT)
    @Operation(summary = "导入数据库表", description = "将选定的数据库表导入为生成配置")
    @PostMapping("/importTable")
    public R<Void> importTable(@Parameter(description = "表名，多个以逗号分隔") String tables) {
        if (StringUtils.isBlank(tables)) {
            return R.fail("请选择要导入的表");
        }
        genTableService.importGenTable(tables.split(","));
        return R.ok();
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:edit')")
    @Log(title = "代码生成", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改生成表配置")
    @PutMapping
    public R<Void> edit(@RequestBody GenTable genTable) {
        return R.by(genTableService.updateGenTable(genTable));
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:remove')")
    @Log(title = "代码生成", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除生成表")
    @DeleteMapping("/{tableIds}")
    public R<Void> remove(@Parameter(description = "表ID数组") @PathVariable Long[] tableIds) {
        return R.by(genTableService.deleteGenTableByIds(tableIds));
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:edit')")
    @Operation(summary = "预览生成代码", description = "返回各模板文件的生成内容")
    @GetMapping("/preview/{tableId}")
    public R<Map<String, String>> preview(@Parameter(description = "表ID") @PathVariable Long tableId) {
        return R.ok(genTableService.previewCode(tableId));
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:code')")
    @Log(title = "代码生成", businessType = BusinessType.GENCODE)
    @Operation(summary = "下载生成代码", description = "按表名生成并打包为 zip 下载")
    @GetMapping("/download")
    public void download(@Parameter(description = "表名，多个以逗号分隔") String tableName, HttpServletResponse response) throws IOException {
        if (StringUtils.isBlank(tableName)) {
            throw new ServiceException("表名不能为空");
        }
        byte[] data = genTableService.downloadCode(tableName.split(","));
        response.reset();
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition", "attachment; filename=\"cangshu-generator.zip\"");
        response.addHeader("Content-Length", String.valueOf(data.length));
        response.getOutputStream().write(data);
        response.getOutputStream().flush();
    }

    @PreAuthorize("@ss.hasPermi('tool:gen:edit')")
    @Log(title = "代码生成", businessType = BusinessType.UPDATE)
    @Operation(summary = "同步数据库表结构", description = "从数据库重新拉取表字段信息")
    @GetMapping("/sync/{tableName}")
    public R<Void> sync(@Parameter(description = "表名") @PathVariable String tableName) {
        genTableService.syncGenTable(tableName);
        return R.ok();
    }
}