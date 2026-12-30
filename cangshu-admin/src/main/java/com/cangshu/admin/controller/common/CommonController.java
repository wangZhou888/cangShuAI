package com.cangshu.admin.controller.common;

import com.cangshu.common.core.domain.R;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.FileUploadUtils;
import com.cangshu.common.utils.StringUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * 通用上传 / 下载。
 */
@Tag(name = "通用工具", description = "文件上传与下载")
@RestController
@RequestMapping("/common")
public class CommonController {

    @Operation(summary = "上传文件", description = "上传单个文件并返回访问地址")
    @PostMapping("/upload")
    public R<Map<String, Object>> uploadFile(@Parameter(description = "上传文件") MultipartFile file) throws IOException {
        String url = FileUploadUtils.upload(file);
        Map<String, Object> data = new HashMap<>(4);
        data.put("url", url);
        data.put("fileName", file.getOriginalFilename());
        return R.ok(data);
    }

    @Operation(summary = "下载文件", description = "按文件名下载，delete 为 true 时下载后删除源文件")
    @GetMapping("/download")
    public void fileDownload(@Parameter(description = "文件名称") String fileName,
                             @Parameter(description = "下载后是否删除源文件") Boolean delete,
                             HttpServletResponse response) throws IOException {
        if (StringUtils.isBlank(fileName)) {
            throw new ServiceException("文件名不能为空");
        }
        Path baseDir = new File(FileUploadUtils.getProfile()).getCanonicalFile().toPath();
        Path target = new File(baseDir.toFile(), fileName).getCanonicalFile().toPath();
        if (!target.startsWith(baseDir) || !Files.isRegularFile(target)) {
            throw new ServiceException("文件不存在或路径非法");
        }
        response.setContentType("application/octet-stream");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition",
                "attachment;filename=" + URLEncoder.encode(target.getFileName().toString(), StandardCharsets.UTF_8));
        try (OutputStream out = response.getOutputStream()) {
            Files.copy(target, out);
        }
        if (Boolean.TRUE.equals(delete)) {
            Files.delete(target);
        }
    }
}