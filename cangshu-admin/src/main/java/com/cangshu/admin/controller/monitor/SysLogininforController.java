package com.cangshu.admin.controller.monitor;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.constant.CacheConstants;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.core.redis.RedisCache;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysLogininfor;
import com.cangshu.system.service.ISysLogininforService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 登录日志监控。
 */
@Tag(name = "登录日志", description = "登录记录的查询、导出、删除、清空与账户解锁")
@RestController
@RequestMapping("/monitor/logininfor")
public class SysLogininforController extends BaseController {

    @Autowired
    private ISysLogininforService logininforService;

    @Autowired
    private RedisCache redisCache;

    @PreAuthorize("@ss.hasPermi('monitor:logininfor:list')")
    @Operation(summary = "分页查询登录日志列表")
    @GetMapping("/list")
    public R<TableData<SysLogininfor>> list(SysLogininfor logininfor) {
        return R.ok(toTable(logininforService.selectLogininforPage(logininfor, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('monitor:logininfor:export')")
    @Log(title = "登录日志", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出登录日志数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysLogininfor logininfor) {
        ExcelUtil<SysLogininfor> util = new ExcelUtil<>(SysLogininfor.class);
        util.exportExcel(response, logininforService.selectLogininforList(logininfor), "登录日志");
    }

    @PreAuthorize("@ss.hasPermi('monitor:logininfor:remove')")
    @Operation(summary = "批量删除登录日志")
    @DeleteMapping("/{infoIds}")
    public R<Void> remove(@Parameter(description = "日志ID数组") @PathVariable Long[] infoIds) {
        return R.by(logininforService.deleteLogininforByIds(infoIds));
    }

    @PreAuthorize("@ss.hasPermi('monitor:logininfor:remove')")
    @Log(title = "登录日志", businessType = BusinessType.CLEAN)
    @Operation(summary = "清空登录日志", description = "删除全部登录记录")
    @DeleteMapping("/clean")
    public R<Void> clean() {
        logininforService.cleanLogininfor();
        return R.ok();
    }

    /** 解锁账号（清除密码错误次数） */
    @Operation(summary = "解锁账户", description = "清除指定用户的密码错误次数，解除登录锁定")
    @PreAuthorize("@ss.hasPermi('monitor:logininfor:unlock')")
    @Log(title = "账户解锁", businessType = BusinessType.OTHER)
    @GetMapping("/unlock/{userName}")
    public R<Void> unlock(@Parameter(description = "登录用户名") @PathVariable String userName) {
        redisCache.deleteObject(CacheConstants.PWD_ERR_CNT_KEY + userName);
        return R.ok();
    }
}