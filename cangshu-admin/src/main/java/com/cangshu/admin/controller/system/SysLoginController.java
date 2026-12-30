package com.cangshu.admin.controller.system;

import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.entity.SysMenu;
import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.core.domain.model.LoginBody;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.utils.CaptchaUtils;
import com.cangshu.common.utils.IdUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.framework.security.TokenService;
import com.cangshu.framework.security.service.SysLoginService;
import com.cangshu.framework.security.service.SysPermissionService;
import com.cangshu.system.service.ISysMenuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 登录 / 登出 / 验证码 / 用户信息与路由。
 */
@Tag(name = "认证授权", description = "登录、登出、验证码、当前用户信息与动态路由")
@RestController
public class SysLoginController extends BaseController {

    @Autowired
    private SysLoginService loginService;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private ISysMenuService menuService;

    @Autowired
    private SysPermissionService permissionService;

    @Autowired
    private RedisCache redisCache;

    @Operation(summary = "用户登录", description = "校验验证码与账号密码，成功后返回 JWT 令牌")
    @PostMapping("/login")
    public R<Map<String, Object>> login(@RequestBody LoginBody loginBody) {
        String token = loginService.login(loginBody.username(), loginBody.password(),
                loginBody.code(), loginBody.uuid());
        Map<String, Object> data = new HashMap<>(2);
        data.put("token", token);
        return R.ok("登录成功", data);
    }

    @Operation(summary = "退出登录", description = "删除 Redis 中的登录会话")
    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest request) {
        loginService.logout(tokenService.getToken(request));
        return R.ok();
    }

    @Operation(summary = "获取当前用户信息", description = "返回用户基本信息、角色与权限集合")
    @GetMapping("/getInfo")
    public R<Map<String, Object>> getInfo() {
        LoginUser loginUser = getLoginUser();
        SysUser user = loginUser.getUser();
        Map<String, Object> data = new HashMap<>(4);
        data.put("user", user);
        data.put("roles", permissionService.getRolePermission(user));
        data.put("permissions", permissionService.getMenuPermission(user));
        return R.ok(data);
    }

    @Operation(summary = "获取动态路由", description = "根据当前用户权限返回菜单路由树")
    @GetMapping("/getRouters")
    public R<List<SysMenu>> getRouters() {
        Long userId = getUserId();
        List<SysMenu> menus = SecurityUtils.isAdmin(userId)
                ? menuService.selectMenuTreeAll()
                : menuService.selectMenuTreeByUserId(userId);
        return R.ok(menus);
    }

    @Operation(summary = "获取登录验证码", description = "返回算术验证码图片与唯一标识 uuid")
    @GetMapping("/captchaImage")
    public R<Map<String, Object>> captchaImage() {
        Map<String, Object> data = new HashMap<>(4);
        boolean enabled = loginService.captchaEnabled();
        data.put("captchaEnabled", enabled);
        if (enabled) {
            CaptchaUtils.CaptchaResult captcha = CaptchaUtils.generate();
            String uuid = IdUtils.simpleUUID();
            redisCache.setCacheObject(CacheConstants.CAPTCHA_CODE_KEY + uuid, captcha.code(), 2, TimeUnit.MINUTES);
            data.put("uuid", uuid);
            data.put("img", captcha.imageBase64());
        }
        return R.ok(data);
    }
}