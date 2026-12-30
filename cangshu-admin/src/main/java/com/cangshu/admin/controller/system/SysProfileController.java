package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.FileUploadUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.framework.security.TokenService;
import com.cangshu.system.service.ISysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * 个人中心：资料 / 密码 / 头像。
 */
@Tag(name = "个人中心", description = "当前登录用户的资料维护、密码修改与头像上传")
@RestController
@RequestMapping("/system/user/profile")
public class SysProfileController extends BaseController {

    @Autowired
    private ISysUserService userService;

    @Autowired
    private TokenService tokenService;

    @Operation(summary = "获取个人信息", description = "返回当前用户资料、角色组与岗位组")
    @GetMapping
    public R<Map<String, Object>> profile() {
        LoginUser loginUser = getLoginUser();
        Map<String, Object> data = new HashMap<>(4);
        data.put("user", loginUser.getUser());
        data.put("roleGroup", userService.selectUserRoleGroup(loginUser.getUsername()));
        data.put("postGroup", userService.selectUserPostGroup(loginUser.getUsername()));
        return R.ok(data);
    }

    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改个人信息")
    @PutMapping
    public R<Void> updateProfile(@RequestBody SysUser user) {
        user.setUserId(getUserId());
        user.setUserName(getUsername());
        if (userService.updateUserProfile(user)) {
            LoginUser loginUser = getLoginUser();
            SysUser cache = loginUser.getUser();
            cache.setNickName(user.getNickName());
            cache.setEmail(user.getEmail());
            cache.setPhonenumber(user.getPhonenumber());
            cache.setSex(user.getSex());
            // 同步回写 Redis 登录缓存，避免刷新后展示旧数据
            tokenService.setLoginUser(loginUser);
            return R.ok();
        }
        return R.fail("修改个人信息失败");
    }

    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改密码", description = "校验旧密码后更新，新密码不能与旧密码相同")
    @PutMapping("/updatePwd")
    public R<Void> updatePwd(String oldPassword, String newPassword) {
        LoginUser loginUser = getLoginUser();
        String currentPassword = loginUser.getUser().getPassword();
        if (!SecurityUtils.matchesPassword(oldPassword, currentPassword)) {
            return R.fail("修改密码失败，旧密码错误");
        }
        if (SecurityUtils.matchesPassword(newPassword, currentPassword)) {
            return R.fail("新密码不能与旧密码相同");
        }
        if (userService.resetPassword(loginUser.getUserId(), newPassword)) {
            loginUser.getUser().setPassword(SecurityUtils.encryptPassword(newPassword));
            return R.ok();
        }
        return R.fail("修改密码失败");
    }

    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    @Operation(summary = "上传头像")
    @PostMapping("/avatar")
    public R<Map<String, Object>> avatar(@Parameter(description = "头像图片文件") @RequestParam("avatarfile") MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) {
            return R.fail("上传文件不能为空");
        }
        String avatar = FileUploadUtils.upload(file);
        userService.updateUserAvatar(getUsername(), avatar);
        // 同步回写 Redis 登录缓存，避免刷新后头像仍为旧值
        LoginUser loginUser = getLoginUser();
        loginUser.getUser().setAvatar(avatar);
        tokenService.setLoginUser(loginUser);
        Map<String, Object> data = new HashMap<>(2);
        data.put("imgUrl", avatar);
        return R.ok("上传成功", data);
    }
}