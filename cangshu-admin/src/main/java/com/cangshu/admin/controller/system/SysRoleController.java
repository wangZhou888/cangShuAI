package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.core.domain.entity.SysDept;
import com.cangshu.common.core.domain.entity.SysRole;
import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysUserRole;
import com.cangshu.system.service.ISysDeptService;
import com.cangshu.system.service.ISysRoleService;
import com.cangshu.system.service.ISysUserService;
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

import java.util.HashMap;
import java.util.Map;

/**
 * 角色管理。
 */
@Tag(name = "角色管理", description = "角色的增删改查、菜单与数据权限分配、用户授权")
@RestController
@RequestMapping("/system/role")
public class SysRoleController extends BaseController {

    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysDeptService deptService;

    @PreAuthorize("@ss.hasPermi('system:role:list')")
    @Operation(summary = "分页查询角色列表")
    @GetMapping("/list")
    public R<TableData<SysRole>> list(SysRole role) {
        return R.ok(toTable(roleService.selectRolePage(role, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:role:export')")
    @Log(title = "角色管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出角色数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysRole role) {
        ExcelUtil<SysRole> util = new ExcelUtil<>(SysRole.class);
        util.exportExcel(response, roleService.selectRoleList(role), "角色数据");
    }

    @PreAuthorize("@ss.hasPermi('system:role:query')")
    @Operation(summary = "获取角色详情")
    @GetMapping("/{roleId}")
    public R<SysRole> getInfo(@Parameter(description = "角色ID") @PathVariable Long roleId) {
        roleService.checkRoleDataScope(roleId);
        return R.ok(roleService.selectRoleById(roleId));
    }

    @PreAuthorize("@ss.hasPermi('system:role:add')")
    @Log(title = "角色管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增角色")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysRole role) {
        return R.by(roleService.insertRole(role));
    }

    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改角色")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysRole role) {
        roleService.checkRoleAllowed(role);
        roleService.checkRoleDataScope(role.getRoleId());
        return R.by(roleService.updateRole(role));
    }

    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "分配角色数据权限")
    @PutMapping("/dataScope")
    public R<Void> dataScope(@RequestBody SysRole role) {
        roleService.checkRoleAllowed(role);
        roleService.checkRoleDataScope(role.getRoleId());
        return R.by(roleService.updateDataScope(role));
    }

    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改角色状态", description = "启用/停用角色")
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@RequestBody SysRole role) {
        roleService.checkRoleAllowed(role);
        roleService.checkRoleDataScope(role.getRoleId());
        return R.by(roleService.updateRoleStatus(role.getRoleId(), role.getStatus()));
    }

    @PreAuthorize("@ss.hasPermi('system:role:remove')")
    @Log(title = "角色管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除角色")
    @DeleteMapping("/{roleIds}")
    public R<Void> remove(@Parameter(description = "角色ID数组") @PathVariable Long[] roleIds) {
        return R.by(roleService.deleteRoleByIds(roleIds));
    }

    @PreAuthorize("@ss.hasPermi('system:role:query')")
    @Operation(summary = "获取角色数据权限部门树", description = "返回全部部门与已勾选部门ID")
    @GetMapping("/deptTree/{roleId}")
    public R<Map<String, Object>> deptTree(@Parameter(description = "角色ID") @PathVariable Long roleId) {
        Map<String, Object> data = new HashMap<>(4);
        data.put("depts", deptService.selectDeptListAll(new SysDept()));
        data.put("checkedKeys", deptService.selectDeptIdsByRoleId(roleId));
        return R.ok(data);
    }

    @PreAuthorize("@ss.hasPermi('system:role:list')")
    @Operation(summary = "查询已分配该角色的用户列表")
    @GetMapping("/authUser/allocatedList")
    public R<TableData<SysUser>> allocatedList(SysUser user) {
        return R.ok(toTable(userService.selectAllocatedPage(user, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:role:list')")
    @Operation(summary = "查询可分配该角色的用户列表")
    @GetMapping("/authUser/unallocatedList")
    public R<TableData<SysUser>> unallocatedList(SysUser user) {
        return R.ok(toTable(userService.selectUnallocatedPage(user, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.GRANT)
    @Operation(summary = "取消用户授权角色")
    @PutMapping("/authUser/cancel")
    public R<Void> cancelAuthUser(@RequestBody SysUserRole userRole) {
        return R.by(roleService.cancelAuthUser(userRole.getRoleId(), userRole.getUserId()));
    }

    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.GRANT)
    @Operation(summary = "批量取消用户授权角色")
    @PutMapping("/authUser/cancelAll")
    public R<Void> cancelAuthUserAll(Long roleId, Long[] userIds) {
        return R.by(roleService.cancelAuthUserAll(roleId, userIds));
    }

    @PreAuthorize("@ss.hasPermi('system:role:edit')")
    @Log(title = "角色管理", businessType = BusinessType.GRANT)
    @Operation(summary = "批量选择用户授权角色")
    @PutMapping("/authUser/selectAll")
    public R<Void> selectAuthUserAll(Long roleId, Long[] userIds) {
        for (Long userId : userIds) {
            userService.insertUserAuth(userId, new Long[]{roleId});
        }
        return R.ok();
    }
}