package com.cangshu.admin.controller.ai;

import com.cangshu.ai.domain.AiSkill;
import com.cangshu.ai.domain.AiSkillDocument;
import com.cangshu.ai.gateway.config.AiGatewayProperties;
import com.cangshu.ai.gateway.rag.DocumentTextExtractor;
import com.cangshu.ai.gateway.rag.SkillRagService;
import com.cangshu.ai.gateway.tool.service.AiFileStore;
import com.cangshu.ai.service.AiSkillService;
import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * AI用户技能Controller。
 * 技能是用户自助维护的个人资产（区别于厂商/模型这类管理员全局目录）：
 * 接口不做 hasRole('admin') 硬校验，但业务层强制按登录人隔离，任何人只能操作自己的技能。
 */
@Tag(name = "AI技能管理", description = "用户自维护技能（对话时选用的系统提示词模板）的增删改查")
@RestController
@RequestMapping("/ai/skill")
public class AiSkillController extends BaseController {

    @Autowired
    private AiSkillService aiSkillService;

    @Autowired
    private SkillRagService skillRagService;

    @Autowired
    private AiGatewayProperties gatewayProperties;

    @PreAuthorize("@ss.hasPermi('ai:skill:list')")
    @Operation(summary = "分页查询本人技能列表")
    @GetMapping("/list")
    public R<TableData<AiSkill>> list(AiSkill entity) {
        return R.ok(toTable(aiSkillService.selectAiSkillPage(entity, pageQuery())));
    }

    @PreAuthorize("@ss.hasAnyPermi('ai:skill:list,ai:gateway:chat,ai:gateway:stream')")
    @Operation(summary = "查询本人启用技能下拉（供对话页选择，不含技能内容）")
    @GetMapping("/optionselect")
    public R<List<AiSkill>> optionselect() {
        return R.ok(aiSkillService.selectAiSkillOptions());
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:query')")
    @Operation(summary = "获取本人技能详情（含技能内容，供编辑回显）")
    @GetMapping("/{id}")
    public R<AiSkill> getInfo(@Parameter(description = "技能ID") @PathVariable Long id) {
        return R.ok(aiSkillService.selectAiSkillById(id));
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:add')")
    @Log(title = "AI技能管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增技能（归属自动为当前登录人）")
    @PostMapping
    public R<Void> add(@Valid @RequestBody AiSkill entity) {
        return R.by(aiSkillService.insertAiSkill(entity));
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:edit')")
    @Log(title = "AI技能管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改本人技能")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody AiSkill entity) {
        return R.by(aiSkillService.updateAiSkill(entity));
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:remove')")
    @Log(title = "AI技能管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除本人技能（非本人ID自动忽略，连带清除知识库）")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@Parameter(description = "技能ID数组") @PathVariable Long[] ids) {
        return R.by(aiSkillService.deleteAiSkillByIds(ids));
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:query')")
    @Operation(summary = "查询本人 rag 技能的知识库文档列表")
    @GetMapping("/{id}/documents")
    public R<List<AiSkillDocument>> documents(@Parameter(description = "技能ID") @PathVariable Long id) {
        return R.ok(skillRagService.listDocuments(id));
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:edit')")
    @Log(title = "AI技能知识库", businessType = BusinessType.INSERT)
    @Operation(summary = "上传知识库文档（txt/md/pdf/docx，提取文本按段落分块向量化入库，原件落盘保存）")
    @PostMapping("/{id}/document")
    public R<AiSkillDocument> uploadDocument(@Parameter(description = "技能ID") @PathVariable Long id,
                                             @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("上传文件为空");
        }
        String filename = StringUtils.stripToEmpty(file.getOriginalFilename());
        if (!DocumentTextExtractor.SUPPORTED_EXTENSIONS.contains(AiFileStore.extension(filename))) {
            throw new ServiceException("仅支持 txt / md / pdf / docx 文档");
        }
        long maxBytes = (long) gatewayProperties.getRag().getMaxDocMb() * 1024 * 1024;
        if (file.getSize() > maxBytes) {
            throw new ServiceException("文档不能超过" + gatewayProperties.getRag().getMaxDocMb() + "MB");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException e) {
            throw new ServiceException("文档读取失败，请重试");
        }
        return R.ok(skillRagService.ingestDocument(id, filename, bytes));
    }

    @PreAuthorize("@ss.hasPermi('ai:skill:edit')")
    @Log(title = "AI技能知识库", businessType = BusinessType.DELETE)
    @Operation(summary = "删除知识库文档（连带分块与向量）")
    @DeleteMapping("/{id}/document/{docId}")
    public R<Void> removeDocument(@Parameter(description = "技能ID") @PathVariable Long id,
                                  @Parameter(description = "文档ID") @PathVariable Long docId) {
        skillRagService.deleteDocument(id, docId);
        return R.ok();
    }
}
