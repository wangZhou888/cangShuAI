package com.cangshu.admin.controller.system;

import com.cangshu.common.annotation.Log;
import com.cangshu.common.core.controller.BaseController;
import com.cangshu.common.core.domain.R;
import com.cangshu.common.core.domain.TableData;
import com.cangshu.common.enums.BusinessType;
import com.cangshu.common.utils.ExcelUtil;
import com.cangshu.system.domain.SysPost;
import com.cangshu.system.service.ISysPostService;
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
 * 岗位管理。
 */
@Tag(name = "岗位管理", description = "岗位的增删改查、导出与下拉选择")
@RestController
@RequestMapping("/system/post")
public class SysPostController extends BaseController {

    @Autowired
    private ISysPostService postService;

    @PreAuthorize("@ss.hasPermi('system:post:list')")
    @Operation(summary = "分页查询岗位列表")
    @GetMapping("/list")
    public R<TableData<SysPost>> list(SysPost post) {
        return R.ok(toTable(postService.selectPostPage(post, pageQuery())));
    }

    @PreAuthorize("@ss.hasPermi('system:post:export')")
    @Log(title = "岗位管理", businessType = BusinessType.EXPORT)
    @Operation(summary = "导出岗位数据")
    @PostMapping("/export")
    public void export(HttpServletResponse response, SysPost post) {
        ExcelUtil<SysPost> util = new ExcelUtil<>(SysPost.class);
        util.exportExcel(response, postService.selectPostList(post), "岗位数据");
    }

    @PreAuthorize("@ss.hasPermi('system:post:query')")
    @Operation(summary = "获取岗位详情")
    @GetMapping("/{postId}")
    public R<SysPost> getInfo(@Parameter(description = "岗位ID") @PathVariable Long postId) {
        return R.ok(postService.selectPostById(postId));
    }

    @PreAuthorize("@ss.hasPermi('system:post:add')")
    @Log(title = "岗位管理", businessType = BusinessType.INSERT)
    @Operation(summary = "新增岗位")
    @PostMapping
    public R<Void> add(@Valid @RequestBody SysPost post) {
        return R.by(postService.insertPost(post));
    }

    @PreAuthorize("@ss.hasPermi('system:post:edit')")
    @Log(title = "岗位管理", businessType = BusinessType.UPDATE)
    @Operation(summary = "修改岗位")
    @PutMapping
    public R<Void> edit(@Valid @RequestBody SysPost post) {
        return R.by(postService.updatePost(post));
    }

    @PreAuthorize("@ss.hasPermi('system:post:remove')")
    @Log(title = "岗位管理", businessType = BusinessType.DELETE)
    @Operation(summary = "批量删除岗位")
    @DeleteMapping("/{postIds}")
    public R<Void> remove(@Parameter(description = "岗位ID数组") @PathVariable Long[] postIds) {
        return R.by(postService.deletePostByIds(postIds));
    }

    @PreAuthorize("@ss.hasPermi('system:post:query')")
    @Operation(summary = "获取岗位下拉列表", description = "返回全部岗位，用于用户分配岗位时选择")
    @GetMapping("/optionselect")
    public R<List<SysPost>> optionselect() {
        return R.ok(postService.selectPostAll());
    }
}