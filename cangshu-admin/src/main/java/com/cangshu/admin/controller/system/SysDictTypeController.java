package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysDictType;
import com.cangshu.system.service.ISysDictTypeService;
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
 * 字典类型管理。
 */
@Tag(name = "字典类型", description = "字典类型的维护、导出与缓存刷新")
@RestController
@RequestMapping("/system/dict/type")
public class SysDictTypeController extends BaseController {

    @Autowired
    private ISysDictTypeService dictTypeService;

    @PreAuthorize("@ss.hasPermi('system:dict:list')")
    @Operation(summary = "分页查询字典类型列表")
    @GetMapping("/list")
    public R<TableData<SysDictType>> list(SysDictType dictType) {
        return R.ok(toTable(dictTypeService.selectDictTypePage(dictType, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:export')")
    @Log(title = "字典类型", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出字典类型数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysDictType dictType) {
        ExcelUtil<SysDictType> util = new ExcelUtil<>(SysDictType.class);
        util.exportExcel(response, dictTypeService.selectDictTypeAll(), "字典类型");
    }

    @PreAuthorize("@ss.hasPermi('system:dict:query')")
    @Operation(summary = "获取字典类型详情")
    @GetMapping("/{dictId}")
    public R<SysDictType> getInfo(@Parameter(description = "字典类型ID") @PathVariable Long dictId) {
        return R.ok(dictTypeService.selectDictTypeById(dictId));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:add')")
    @Log(title = "字典类型", businessType = BusinessType.INSERT)
    @Operation(summary = "新增字典类型")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysDictType dictType) {
        return R.by(dictTypeService.insertDictType(dictType));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:edit')")
    @Log(title = "字典类型", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改字典类型")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysDictType dictType) {
        return R.by(dictTypeService.updateDictType(dictType));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:remove')")
    @Log(title = "字典类型", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除字典类型")
    @DeleteMapping("/{dictIds}")
    public R<Void> remove(@Parameter(description = "字典类型ID数组") @PathVariable Long[] dictIds) {
        return R.by(dictTypeService.deleteDictTypeByIds(dictIds));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:remove')")
    @Log(title = "字典类型", businessType = BusinessType.CLEAN)
    @Operation(summary = "刷新字典缓存", description = "清空并重新加载字典缓存")
    @DeleteMapping("/refreshCache")
    public R<Void> refreshCache() {
        dictTypeService.resetDictCache();
        return R.ok();
    }

    @Operation(summary = "获取字典类型下拉列表")
    @GetMapping("/optionselect")
    public R<List<SysDictType>> optionselect() {
        return R.ok(dictTypeService.selectDictTypeAll());
    }
}