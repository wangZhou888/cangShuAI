package com.cangshu.admin.controller.ai;

import com.cangshu.ai.domain.AiVendor;
import com.cangshu.ai.service.AiVendorService;
import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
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

import java.util.List;

/**
 * AI大模型厂商Controller
 */
@Tag(name = "AI厂商管理", description = "AI大模型厂商的增删改查与导出")
@RestController
@RequestMapping("/ai/vendor")
public class AiVendorController extends BaseController {

    @Autowired
    private AiVendorService aiVendorService;

    @PreAuthorize("@ss.hasPermi('ai:vendor:list')")
    @Operation(summary = "分页查询厂商列表")
    @GetMapping("/list")
    public R<TableData<AiVendor>> list(AiVendor entity) {
        return R.ok(toTable(aiVendorService.selectAiVendorPage(entity, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('ai:vendor:export')")
    @Log(title = "AI厂商管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出厂商数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, AiVendor entity) {
        List<AiVendor> list = aiVendorService.selectAiVendorList(entity);
        ExcelUtil<AiVendor> util = new ExcelUtil<>(AiVendor.class);
        util.exportExcel(response, list, "AI厂商数据");
    }

    @PreAuthorize("@ss.hasAnyPermi('ai:vendor:list,ai:model:list,ai:apikey:list,ai:calllog:list,ai:conversation:list,ai:gateway:chat,ai:gateway:stream')")
    @Operation(summary = "查询启用状态的厂商下拉选项（供其它 AI 页面选择，无需厂商管理菜单）")
    @GetMapping("/optionselect")
    public R<List<AiVendor>> optionselect() {
        return R.ok(aiVendorService.selectAiVendorOptions());
    }

    @PreAuthorize("@ss.hasPermi('ai:vendor:query')")
    @Operation(summary = "获取厂商详情")
    @GetMapping("/{id}")
    public R<AiVendor> getInfo(@Parameter(description = "厂商ID") @PathVariable Long id) {
        return R.ok(aiVendorService.selectAiVendorById(id));
    }

    @PreAuthorize("@ss.hasRole('admin') and @ss.hasPermi('ai:vendor:add')")
    @Log(title = "AI厂商管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增厂商（仅管理员）")
    @PostMapping
    public R<Void> add(@Valid @RequestBody AiVendor entity) {
        return R.by(aiVendorService.insertAiVendor(entity));
    }

    @PreAuthorize("@ss.hasRole('admin') and @ss.hasPermi('ai:vendor:edit')")
    @Log(title = "AI厂商管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改厂商（仅管理员）")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody AiVendor entity) {
        return R.by(aiVendorService.updateAiVendor(entity));
    }

    @PreAuthorize("@ss.hasRole('admin') and @ss.hasPermi('ai:vendor:remove')")
    @Log(title = "AI厂商管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除厂商（仅管理员）")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@Parameter(description = "厂商ID数组") @PathVariable Long[] ids) {
        return R.by(aiVendorService.deleteAiVendorByIds(ids));
    }
}
