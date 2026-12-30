package com.cangshu.admin.controller.monitor;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.PageQuery;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.system.service.ISysUserOnlineService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 在线用户监控（数据来源于 Redis 登录缓存）。
 */
@Tag(name = "在线用户", description = "当前在线会话的查询与强制退出")
@RestController
@RequestMapping("/monitor/online")
public class SysUserOnlineController extends BaseController {

    @Autowired
    private ISysUserOnlineService userOnlineService;

    @Autowired
    private RedisCache redisCache;

    @PreAuthorize("@ss.hasPermi('monitor:online:list')")
    @Operation(summary = "分页查询在线用户列表", description = "按IP与用户名过滤当前在线会话")
    @GetMapping("/list")
    public R<TableData<LoginUser>> list(@Parameter(description = "登录IP") String ipaddr,
                                        @Parameter(description = "用户名称") String userName) {
        List<LoginUser> onlineUsers = userOnlineService.selectOnlineUserList(ipaddr, userName);
        PageQuery pageQuery = pageQuery();
        int from = Math.max(0, (pageQuery.getPageNum() - 1) * pageQuery.getPageSize());
        List<LoginUser> rows = from >= onlineUsers.size()
                ? List.of()
                : onlineUsers.subList(from, Math.min(onlineUsers.size(), from + pageQuery.getPageSize()));
        return R.ok(TableData.of(rows, onlineUsers.size()));
    }

    /** 强退用户：按登录令牌标识删除 Redis 中的登录状态 */
    @Operation(summary = "强制退出在线用户", description = "根据登录令牌删除 Redis 会话")
    @PreAuthorize("@ss.hasPermi('monitor:online:forceLogout')")
    @Log(title = "在线用户", businessType = BusinessType.FORCE)
    @DeleteMapping("/{tokenId}")
    public R<Void> forceLogout(@Parameter(description = "登录令牌标识") @PathVariable String tokenId) {
        redisCache.deleteObject(CacheConstants.LOGIN_TOKEN_KEY + tokenId);
        return R.ok("强退成功", null);
    }
}