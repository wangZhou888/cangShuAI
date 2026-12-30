package com.cangshu.admin.controller.ai;

import com.cangshu.ai.domain.AiModel;
import com.cangshu.ai.service.AiModelService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * AI模型信息Controller
 */
@Tag(name = "AI模型管理", description = "AI模型的增删改查与导出")
@RestController
@RequestMapping("/ai/model")
public class AiModelController extends BaseController {

    @Autowired
    private AiModelService aiModelService;

    @PreAuthorize("@ss.hasPermi('ai:model:list')")
    @Operation(summary = "分页查询模型列表")
    @GetMapping("/list")
    public R<TableData<AiModel>> list(AiModel entity) {
        return R.ok(toTable(aiModelService.selectAiModelPage(entity, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('ai:model:export')")
    @Log(title = "AI模型管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出模型数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, AiModel entity) {
        List<AiModel> list = aiModelService.selectAiModelList(entity);
        ExcelUtil<AiModel> util = new ExcelUtil<>(AiModel.class);
        util.exportExcel(response, list, "AI模型数据");
    }

    @PreAuthorize("@ss.hasAnyPermi('ai:vendor:list,ai:model:list,ai:apikey:list,ai:calllog:list,ai:conversation:list,ai:gateway:chat,ai:gateway:stream')")
    @Operation(summary = "查询启用状态的模型下拉选项（可按厂商/类型收窄，供其它 AI 页面选择）")
    @GetMapping("/optionselect")
    public R<List<AiModel>> optionselect(
            @Parameter(description = "归属厂商ID") @RequestParam(required = false) Long vendorId,
            @Parameter(description = "模型类型") @RequestParam(required = false) String modelType) {
        return R.ok(aiModelService.selectAiModelOptions(vendorId, modelType));
    }

    @PreAuthorize("@ss.hasPermi('ai:model:query')")
    @Operation(summary = "获取模型详情")
    @GetMapping("/{id}")
    public R<AiModel> getInfo(@Parameter(description = "模型ID") @PathVariable Long id) {
        return R.ok(aiModelService.selectAiModelById(id));
    }

    @PreAuthorize("@ss.hasRole('admin') and @ss.hasPermi('ai:model:add')")
    @Log(title = "AI模型管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增模型（仅管理员）")
    @PostMapping
    public R<Void> add(@Valid @RequestBody AiModel entity) {
        return R.by(aiModelService.insertAiModel(entity));
    }

    @PreAuthorize("@ss.hasRole('admin') and @ss.hasPermi('ai:model:edit')")
    @Log(title = "AI模型管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改模型（仅管理员）")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody AiModel entity) {
        return R.by(aiModelService.updateAiModel(entity));
    }

    @PreAuthorize("@ss.hasRole('admin') and @ss.hasPermi('ai:model:remove')")
    @Log(title = "AI模型管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除模型（仅管理员）")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@Parameter(description = "模型ID数组") @PathVariable Long[] ids) {
        return R.by(aiModelService.deleteAiModelByIds(ids));
    }
}
