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
import com.cangshu.system.service.ISysDeptService;
import com.cangshu.system.service.ISysPostService;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 用户管理。
 */
@Tag(name = "用户管理", description = "用户的增删改查、导入导出、状态变更与角色分配")
@RestController
@RequestMapping("/system/user")
public class SysUserController extends BaseController {

    @Autowired
    private ISysUserService userService;

    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private ISysPostService postService;

    @Autowired
    private ISysDeptService deptService;

    @PreAuthorize("@ss.hasPermi('system:user:list')")
    @Operation(summary = "分页查询用户列表")
    @GetMapping("/list")
    public R<TableData<SysUser>> list(SysUser user) {
        return R.ok(toTable(userService.selectUserPage(user, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:user:export')")
    @Log(title = "用户管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出用户数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysUser user) {
        ExcelUtil<SysUser> util = new ExcelUtil<>(SysUser.class);
        util.exportExcel(response, userService.selectUserList(user), "用户数据");
    }

    @PreAuthorize("@ss.hasPermi('system:user:import')")
    @Log(title = "用户管理", businessType = BusinessType.IMPORT)
    @Operation(summary = "导入用户数据", description = "上传 Excel 批量导入，updateSupport 控制是否更新已存在的用户")
    @PostMapping("/importData")
    public R<Void> importData(MultipartFile file, boolean updateSupport) throws Exception {
        ExcelUtil<SysUser> util = new ExcelUtil<>(SysUser.class);
        List<SysUser> userList = util.importExcel(file, 1);
        String message = userService.importUser(userList, updateSupport, getUsername());
        return R.ok(message, null);
    }

    @Operation(summary = "下载用户导入模板")
    @PostMapping("/importTemplate")
    public void importTemplate(HttpServletResponse response) {
        ExcelUtil<SysUser> util = new ExcelUtil<>(SysUser.class);
        util.exportExcel(response, List.of(), "用户数据");
    }

    @PreAuthorize("@ss.hasPermi('system:user:query')")
    @Operation(summary = "获取用户详情", description = "新增时(userId为空)返回全部角色；传 userId 时返回该用户及其角色、岗位")
    @GetMapping({"/", "/{userId}"})
    public R<Map<String, Object>> getInfo(@Parameter(description = "用户ID，为空表示新增初始化") @PathVariable(value = "userId", required = false) Long userId) {
        Map<String, Object> data = new HashMap<>(8);
        if (userId == null) {
            data.put("roles", roleService.selectRoleList(new SysRole()));
        } else {
            userService.checkUserDataScope(userId);
            data.put("user", userService.selectUserById(userId));
            data.put("roles", roleService.selectRolesByUserId(userId));
        }
        data.put("posts", postService.selectPostAll());
        return R.ok(data);
    }

    @Operation(summary = "获取部门树列表", description = "用于用户列表左侧部门筛选")
    @GetMapping("/deptTree")
    public R<List<SysDept>> deptTree(SysDept dept) {
        return R.ok(deptService.selectDeptListAll(dept));
    }

    @PreAuthorize("@ss.hasPermi('system:user:add')")
    @Log(title = "用户管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增用户")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysUser user) {
        return R.by(userService.insertUser(user));
    }

    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改用户")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysUser user) {
        return R.by(userService.updateUser(user));
    }

    @PreAuthorize("@ss.hasPermi('system:user:remove')")
    @Log(title = "用户管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除用户")
    @DeleteMapping("/{userIds}")
    public R<Void> remove(@Parameter(description = "用户ID数组") @PathVariable Long[] userIds) {
        for (Long userId : userIds) {
            SysUser target = new SysUser();
            target.setUserId(userId);
            userService.checkUserAllowed(target);
            userService.checkUserDataScope(userId);
        }
        return R.by(userService.deleteUserByIds(userIds));
    }

    @PreAuthorize("@ss.hasPermi('system:user:resetPwd')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "重置用户密码")
    @PutMapping("/resetPwd")
    public R<Void> resetPwd(@RequestBody SysUser user) {
        userService.checkUserAllowed(user);
        return R.by(userService.resetPassword(user.getUserId(), user.getPassword()));
    }

    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改用户状态", description = "启用/停用用户")
    @PutMapping("/changeStatus")
    public R<Void> changeStatus(@RequestBody SysUser user) {
        userService.checkUserAllowed(user);
        return R.by(userService.updateUserStatus(user.getUserId(), user.getStatus()));
    }

    @PreAuthorize("@ss.hasPermi('system:user:query')")
    @Operation(summary = "获取用户已分配角色", description = "返回用户及其关联的角色列表")
    @GetMapping("/authRole/{userId}")
    public R<Map<String, Object>> authRole(@Parameter(description = "用户ID") @PathVariable Long userId) {
        Map<String, Object> data = new HashMap<>(4);
        data.put("user", userService.selectUserById(userId));
        data.put("roles", roleService.selectRolesByUserId(userId));
        return R.ok(data);
    }

    @PreAuthorize("@ss.hasPermi('system:user:edit')")
    @Log(title = "用户管理", businessType = BusinessType.GRANT)
    @Operation(summary = "为用户分配角色")
    @PutMapping("/authRole")
    public R<Void> insertAuthRole(@RequestBody SysUser user) {
        return R.by(userService.insertUserAuth(user.getUserId(), user.getRoleIds()));
    }
}