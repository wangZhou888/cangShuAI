package com.cangshu.admin.controller.common;

import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.FileUploadUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mockStatic;

class CommonControllerTest {

    @TempDir
    Path tempDir;

    private final CommonController controller = new CommonController();

    @Test
    void rejectsSiblingDirectoryWithSamePrefix() throws IOException {
        Path baseDir = Files.createDirectory(tempDir.resolve("uploadPath"));
        Path siblingDir = Files.createDirectory(tempDir.resolve("uploadPathEvil"));
        Files.writeString(siblingDir.resolve("secret.txt"), "secret", StandardCharsets.UTF_8);

        try (MockedStatic<FileUploadUtils> files = mockStatic(FileUploadUtils.class)) {
            files.when(FileUploadUtils::getProfile).thenReturn(baseDir.toString());
            ServiceException exception = assertThrows(ServiceException.class,
                    () -> controller.fileDownload("../uploadPathEvil/secret.txt", false, new MockHttpServletResponse()));
            assertEquals("文件不存在或路径非法", exception.getMessage());
        }
    }

    @Test
    void downloadsFileInsideNestedDirectory() throws IOException {
        Path baseDir = Files.createDirectory(tempDir.resolve("uploadPath"));
        Path nestedDir = Files.createDirectory(baseDir.resolve("nested"));
        Files.writeString(nestedDir.resolve("hello.txt"), "hello", StandardCharsets.UTF_8);
        MockHttpServletResponse response = new MockHttpServletResponse();

        try (MockedStatic<FileUploadUtils> files = mockStatic(FileUploadUtils.class)) {
            files.when(FileUploadUtils::getProfile).thenReturn(baseDir.toString());
            controller.fileDownload("nested/hello.txt", false, response);
        }

        assertEquals("hello", response.getContentAsString(StandardCharsets.UTF_8));
    }
}
