package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.entity.SysMenu;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.system.service.ISysMenuService;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 菜单管理。
 */
@Tag(name = "菜单管理", description = "菜单（目录/菜单/按钮）的维护与树形查询")
@RestController
@RequestMapping("/system/menu")
public class SysMenuController extends BaseController {

    @Autowired
    private ISysMenuService menuService;

    @PreAuthorize("@ss.hasPermi('system:menu:list')")
    @Operation(summary = "查询菜单列表", description = "返回按父子关系组装的菜单树（含目录/菜单/按钮）")
    @GetMapping("/list")
    public R<List<SysMenu>> list(SysMenu menu) {
        return R.ok(menuService.selectMenuTree(menu, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('system:menu:query')")
    @Operation(summary = "获取菜单详情")
    @GetMapping("/{menuId}")
    public R<SysMenu> getInfo(@Parameter(description = "菜单ID") @PathVariable Long menuId) {
        return R.ok(menuService.selectMenuById(menuId));
    }

    @Operation(summary = "获取菜单树", description = "用于上级菜单选择")
    @GetMapping("/treeselect")
    public R<List<SysMenu>> treeselect(SysMenu menu) {
        return R.ok(menuService.selectMenuList(menu, getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('system:menu:query')")
    @Operation(summary = "获取角色菜单树", description = "返回全部菜单与角色已勾选的菜单ID")
    @GetMapping("/roleMenuTreeselect/{roleId}")
    public R<Map<String, Object>> roleMenuTreeselect(@Parameter(description = "角色ID") @PathVariable Long roleId) {
        Map<String, Object> data = new HashMap<>(4);
        data.put("menus", menuService.selectMenuList(new SysMenu(), getUserId()));
        data.put("checkedKeys", menuService.selectMenuListByRoleId(roleId));
        return R.ok(data);
    }

    @PreAuthorize("@ss.hasPermi('system:menu:add')")
    @Log(title = "菜单管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增菜单")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysMenu menu) {
        return R.by(menuService.insertMenu(menu));
    }

    @PreAuthorize("@ss.hasPermi('system:menu:edit')")
    @Log(title = "菜单管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改菜单")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysMenu menu) {
        return R.by(menuService.updateMenu(menu));
    }

    @PreAuthorize("@ss.hasPermi('system:menu:remove')")
    @Log(title = "菜单管理", businessType = BusinessType.DELETE)
    @Operation(summary = "删除菜单")
    @DeleteMapping("/{menuId}")
    public R<Void> remove(@Parameter(description = "菜单ID") @PathVariable Long menuId) {
        return R.by(menuService.deleteMenuById(menuId));
    }
}