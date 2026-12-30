package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.entity.SysDept;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.system.service.ISysDeptService;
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

import java.util.List;

/**
 * 部门管理。
 */
@Tag(name = "部门管理", description = "部门（组织架构树）的增删改查与树形查询")
@RestController
@RequestMapping("/system/dept")
public class SysDeptController extends BaseController {

    @Autowired
    private ISysDeptService deptService;

    @PreAuthorize("@ss.hasPermi('system:dept:list')")
    @Operation(summary = "查询部门列表")
    @GetMapping("/list")
    public R<List<SysDept>> list(SysDept dept) {
        return R.ok(deptService.selectDeptList(dept));
    }

    @Operation(summary = "获取部门树", description = "用于上级部门选择")
    @GetMapping("/treeselect")
    public R<List<SysDept>> treeselect(SysDept dept) {
        return R.ok(deptService.selectDeptListAll(dept));
    }

    @PreAuthorize("@ss.hasPermi('system:dept:list')")
    @Operation(summary = "查询部门列表（排除节点）", description = "排除指定部门及其子孙，用于修改时选择上级")
    @GetMapping("/list/exclude/{deptId}")
    public R<List<SysDept>> excludeChild(@Parameter(description = "需排除的部门ID") @PathVariable Long deptId) {
        List<SysDept> depts = deptService.selectDeptListAll(new SysDept());
        depts.removeIf(dept -> dept.getDeptId().equals(deptId)
                || StringUtils.containsAny(dept.getAncestors(), "," + deptId + ","));
        return R.ok(depts);
    }

    @PreAuthorize("@ss.hasPermi('system:dept:query')")
    @Operation(summary = "获取部门详情")
    @GetMapping("/{deptId}")
    public R<SysDept> getInfo(@Parameter(description = "部门ID") @PathVariable Long deptId) {
        deptService.checkDeptDataScope(deptId);
        return R.ok(deptService.selectDeptById(deptId));
    }

    @PreAuthorize("@ss.hasPermi('system:dept:add')")
    @Log(title = "部门管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增部门")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysDept dept) {
        return R.by(deptService.insertDept(dept));
    }

    @PreAuthorize("@ss.hasPermi('system:dept:edit')")
    @Log(title = "部门管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改部门")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysDept dept) {
        deptService.checkDeptDataScope(dept.getDeptId());
        return R.by(deptService.updateDept(dept));
    }

    @PreAuthorize("@ss.hasPermi('system:dept:remove')")
    @Log(title = "部门管理", businessType = BusinessType.DELETE)
    @Operation(summary = "删除部门")
    @DeleteMapping("/{deptId}")
    public R<Void> remove(@Parameter(description = "部门ID") @PathVariable Long deptId) {
        deptService.checkDeptDataScope(deptId);
        return R.by(deptService.deleteDeptById(deptId));
    }
}