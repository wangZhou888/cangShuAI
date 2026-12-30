package com.cangshu.admin.controller.ai;

import com.cangshu.ai.domain.AiApiKey;
import com.cangshu.ai.service.AiApiKeyService;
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
 * 用户API Key密钥Controller
 */
@Tag(name = "AI密钥管理", description = "用户API密钥的增删改查与导出")
@RestController
@RequestMapping("/ai/apikey")
public class AiApiKeyController extends BaseController {

    @Autowired
    private AiApiKeyService aiApiKeyService;

    @PreAuthorize("@ss.hasPermi('ai:apikey:list')")
    @Operation(summary = "分页查询密钥列表")
    @GetMapping("/list")
    public R<TableData<AiApiKey>> list(AiApiKey entity) {
        return R.ok(toTable(aiApiKeyService.selectAiApiKeyPage(entity, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('ai:apikey:export')")
    @Log(title = "AI密钥管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出密钥数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, AiApiKey entity) {
        List<AiApiKey> list = aiApiKeyService.selectAiApiKeyList(entity);
        ExcelUtil<AiApiKey> util = new ExcelUtil<>(AiApiKey.class);
        util.exportExcel(response, list, "AI密钥数据");
    }

    @PreAuthorize("@ss.hasPermi('ai:apikey:query')")
    @Operation(summary = "获取密钥详情")
    @GetMapping("/{id}")
    public R<AiApiKey> getInfo(@Parameter(description = "密钥ID") @PathVariable Long id) {
        return R.ok(aiApiKeyService.selectAiApiKeyById(id));
    }

    @PreAuthorize("@ss.hasPermi('ai:apikey:add')")
    @Log(title = "AI密钥管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增密钥")
    @PostMapping
    public R<Void> add(@Valid @RequestBody AiApiKey entity) {
        return R.by(aiApiKeyService.insertAiApiKey(entity));
    }

    @PreAuthorize("@ss.hasPermi('ai:apikey:edit')")
    @Log(title = "AI密钥管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改密钥")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody AiApiKey entity) {
        return R.by(aiApiKeyService.updateAiApiKey(entity));
    }

    @PreAuthorize("@ss.hasPermi('ai:apikey:remove')")
    @Log(title = "AI密钥管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除密钥")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@Parameter(description = "密钥ID数组") @PathVariable Long[] ids) {
        return R.by(aiApiKeyService.deleteAiApiKeyByIds(ids));
    }
}
