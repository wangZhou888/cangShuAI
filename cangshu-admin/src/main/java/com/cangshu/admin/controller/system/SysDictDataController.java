package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysDictData;
import com.cangshu.system.service.ISysDictDataService;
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
 * 字典数据管理。
 */
@Tag(name = "字典数据", description = "字典数据的维护与按类型查询")
@RestController
@RequestMapping("/system/dict/data")
public class SysDictDataController extends BaseController {

    @Autowired
    private ISysDictDataService dictDataService;

    @Autowired
    private ISysDictTypeService dictTypeService;

    @PreAuthorize("@ss.hasPermi('system:dict:list')")
    @Operation(summary = "分页查询字典数据列表")
    @GetMapping("/list")
    public R<TableData<SysDictData>> list(SysDictData dictData) {
        return R.ok(toTable(dictDataService.selectDictDataPage(dictData, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:export')")
    @Log(title = "字典数据", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出字典数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysDictData dictData) {
        ExcelUtil<SysDictData> util = new ExcelUtil<>(SysDictData.class);
        util.exportExcel(response, dictDataService.selectDictDataList(dictData), "字典数据");
    }

    /** 字典数据列表（按字典类型，前端全局字典组件使用） */
    @Operation(summary = "按字典类型获取数据", description = "前端全局字典组件使用")
    @GetMapping("/type/{dictType}")
    public R<List<SysDictData>> dictType(@Parameter(description = "字典类型标识") @PathVariable String dictType) {
        return R.ok(dictTypeService.selectDictDataByType(dictType));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:query')")
    @Operation(summary = "获取字典数据详情")
    @GetMapping("/{dictCode}")
    public R<SysDictData> getInfo(@Parameter(description = "字典数据编码") @PathVariable Long dictCode) {
        return R.ok(dictDataService.selectDictDataById(dictCode));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:add')")
    @Log(title = "字典数据", businessType = BusinessType.INSERT)
    @Operation(summary = "新增字典数据")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysDictData dictData) {
        return R.by(dictDataService.insertDictData(dictData));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:edit')")
    @Log(title = "字典数据", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改字典数据")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysDictData dictData) {
        return R.by(dictDataService.updateDictData(dictData));
    }

    @PreAuthorize("@ss.hasPermi('system:dict:remove')")
    @Log(title = "字典数据", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除字典数据")
    @DeleteMapping("/{dictCodes}")
    public R<Void> remove(@Parameter(description = "字典数据编码数组") @PathVariable Long[] dictCodes) {
        return R.by(dictDataService.deleteDictDataByIds(dictCodes));
    }
}