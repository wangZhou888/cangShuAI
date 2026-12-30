package com.cangshu.common.utils;

import com.cangshu.common.constant.Constants;
import com.cangshu.common.exception.ServiceException;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Locale;

/**
 * 文件上传工具：白名单校验 + UUID 重命名 + 日期分目录。
 */
public class FileUploadUtils {

    /** 默认单文件大小上限：50MB */
    public static final long DEFAULT_MAX_SIZE = 50 * 1024 * 1024L;

    /** 文件名最大长度 */
    public static final int FILE_NAME_MAX_LENGTH = 100;

    private static final String PROFILE_PROPERTY = "cangshu.profile";
    private static final String DEFAULT_PROFILE = "./uploadPath";

    public static String getProfile() {
        return SpringUtils.getProperty(PROFILE_PROPERTY, DEFAULT_PROFILE);
    }

    /** 上传文件（默认白名单），返回可访问路径（/profile/...） */
    public static String upload(MultipartFile file) throws IOException {
        return upload(file, MimeTypeUtils.DEFAULT_ALLOWED_EXTENSION);
    }

    public static String upload(MultipartFile file, String[] allowedExtension) throws IOException {
        return upload(getProfile(), file, allowedExtension);
    }

    public static String upload(String baseDir, MultipartFile file, String[] allowedExtension) throws IOException {
        assertAllowed(file, allowedExtension);
        String fileName = extractFilename(file);
        File dest = getAbsoluteFile(baseDir, fileName);
        file.transferTo(dest.getAbsoluteFile());
        return Constants.RESOURCE_PREFIX + "/" + fileName;
    }

    /** 校验大小与扩展名白名单 */
    public static void assertAllowed(MultipartFile file, String[] allowedExtension) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("上传文件不能为空");
        }
        long size = file.getSize();
        if (size > DEFAULT_MAX_SIZE) {
            throw new ServiceException("上传文件大小超过限制：" + (DEFAULT_MAX_SIZE / 1024 / 1024) + "MB");
        }
        String extension = FileTypeUtils.getExtension(file.getOriginalFilename());
        if (allowedExtension != null && !Arrays.asList(allowedExtension).contains(extension)) {
            throw new ServiceException("文件类型不允许：" + extension);
        }
    }

    /** 生成日期目录 + UUID 文件名 */
    public static String extractFilename(MultipartFile file) {
        String extension = FileTypeUtils.getExtension(file.getOriginalFilename());
        String datePath = DateUtils.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        return datePath + "/" + IdUtils.randomUUID() + (StringUtils.isBlank(extension) ? "" : "." + extension.toLowerCase(Locale.ROOT));
    }

    public static File getAbsoluteFile(String uploadDir, String fileName) {
        File desc = new File(uploadDir + File.separator + fileName);
        if (!desc.getParentFile().exists() && !desc.getParentFile().mkdirs()) {
            throw new ServiceException("创建上传目录失败：" + desc.getParent());
        }
        return desc;
    }
}