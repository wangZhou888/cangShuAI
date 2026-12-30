package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysConfig;
import com.cangshu.system.service.ISysConfigService;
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

/**
 * 参数配置管理。
 */
@Tag(name = "参数配置", description = "系统参数的增删改查、导出与缓存刷新")
@RestController
@RequestMapping("/system/config")
public class SysConfigController extends BaseController {

    @Autowired
    private ISysConfigService configService;

    @PreAuthorize("@ss.hasPermi('system:config:list')")
    @Operation(summary = "分页查询参数列表")
    @GetMapping("/list")
    public R<TableData<SysConfig>> list(SysConfig config) {
        return R.ok(toTable(configService.selectConfigPage(config, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:config:export')")
    @Log(title = "参数管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出参数数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysConfig config) {
        ExcelUtil<SysConfig> util = new ExcelUtil<>(SysConfig.class);
        util.exportExcel(response, configService.selectConfigList(config), "参数数据");
    }

    /** 按键名取参数值（前端读取功能开关） */
    @Operation(summary = "按键名获取参数值", description = "前端读取功能开关等配置")
    @GetMapping("/configKey/{configKey}")
    public R<String> getConfigKey(@Parameter(description = "参数键名") @PathVariable String configKey) {
        return R.ok(configService.selectConfigValueByKey(configKey));
    }

    @PreAuthorize("@ss.hasPermi('system:config:query')")
    @Operation(summary = "获取参数详情")
    @GetMapping("/{configId}")
    public R<SysConfig> getInfo(@Parameter(description = "参数ID") @PathVariable Long configId) {
        return R.ok(configService.selectConfigById(configId));
    }

    @PreAuthorize("@ss.hasPermi('system:config:add')")
    @Log(title = "参数管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增参数")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysConfig config) {
        return R.by(configService.insertConfig(config));
    }

    @PreAuthorize("@ss.hasPermi('system:config:edit')")
    @Log(title = "参数管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改参数")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysConfig config) {
        return R.by(configService.updateConfig(config));
    }

    @PreAuthorize("@ss.hasPermi('system:config:remove')")
    @Log(title = "参数管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除参数")
    @DeleteMapping("/{configIds}")
    public R<Void> remove(@Parameter(description = "参数ID数组") @PathVariable Long[] configIds) {
        return R.by(configService.deleteConfigByIds(configIds));
    }

    @PreAuthorize("@ss.hasPermi('system:config:remove')")
    @Log(title = "参数管理", businessType = BusinessType.CLEAN)
    @Operation(summary = "刷新参数缓存", description = "清空并重新加载参数配置缓存")
    @DeleteMapping("/refreshCache")
    public R<Void> refreshCache() {
        configService.resetConfigCache();
        return R.ok();
    }
}