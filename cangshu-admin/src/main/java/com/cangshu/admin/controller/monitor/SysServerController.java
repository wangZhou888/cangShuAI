package com.cangshu.admin.controller.monitor;

import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.framework.util.Server;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 服务监控。
 */
@Tag(name = "服务监控", description = "服务器 JVM/CPU/内存/磁盘等运行状态")
@RestController
@RequestMapping("/monitor/server")
public class SysServerController extends BaseController {

    @PreAuthorize("@ss.hasPermi('monitor:server:list')")
    @Operation(summary = "获取服务器信息", description = "返回 JVM、CPU、内存、磁盘等运行时监控数据")
    @GetMapping
    public R<Server> server() {
        return R.ok(new Server());
    }
}