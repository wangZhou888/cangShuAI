package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.service.AiFileStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * write_file 工具的落盘行为：只验「写到哪、写成什么、什么情况不写」。
 * 计耗时与明细落库由 ToolCallRecorder 统一负责，不在本用例范围内。
 */
class WriteFileToolTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final AiToolContext CONTEXT =
            new AiToolContext(7L, "仓鼠", "127.0.0.1", "req-1", "conv-1");

    @TempDir
    private Path profile;

    private WriteFileTool tool;

    @BeforeEach
    void setUp() {
        tool = new WriteFileTool(new AiFileStore(profile.toString()));
    }

    @Test
    void writesMarkdownUnderProfileAndReturnsProfileUrl() throws IOException {
        JsonNode result = execute("""
                {"filename":"双色球近50期分析.md","content":"# 分析\\n\\n| 期号 | 红球 |\\n|---|---|"}""");

        assertTrue(result.path("success").asBoolean());
        String filePath = result.path("filePath").asString();
        assertEquals("双色球近50期分析.md", result.path("fileName").asString());
        // 固定前缀 + 日期分目录 + 短 UUID，保证不覆盖历史产物且能被 /profile 静态映射取到
        assertTrue(filePath.matches("/profile/ai-files/\\d{4}/\\d{2}/\\d{2}/[\\w-]{22}-双色球近50期分析\\.md"),
                filePath);

        Path written = profile.resolve(filePath.substring("/profile/".length()));
        assertTrue(Files.isRegularFile(written));
        assertEquals("# 分析\n\n| 期号 | 红球 |\n|---|---|\n", Files.readString(written, StandardCharsets.UTF_8));
        assertEquals(Files.size(written), result.path("sizeBytes").asInt());
        assertTrue(result.path("charCount").asInt() > 0);
    }

    @ParameterizedTest
    @ValueSource(strings = {"报告", "报告.MD", "报告.markdown", "报告.md"})
    void defaultsToMarkdownExtension(String filename) throws IOException {
        JsonNode result = execute(arguments(filename, "正文"));

        assertTrue(result.path("success").asBoolean(), result.toString());
        assertEquals("报告.md", result.path("fileName").asString());
        assertEquals("正文\n", Files.readString(singleFile()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.txt", "b.csv", "c.json", "d.yml", "e.yaml", "f.xml", "g.sql", "h.log"})
    void acceptsPlainTextExtensions(String filename) {
        JsonNode result = execute(arguments(filename, "x"));
        assertTrue(result.path("success").asBoolean(), filename + " -> " + result.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"恶意脚本.html", "页面.htm", "图标.svg", "木马.jsp", "脚本.exe"})
    void rejectsExtensionsOutsideWhitelistWithoutWriting(String filename) throws IOException {
        JsonNode result = execute(arguments(filename, "x"));

        assertFalse(result.path("success").asBoolean());
        assertTrue(result.path("message").asString().contains("仅支持"), result.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // 带目录的地址只取末段，越界段直接丢掉
            "../../../../etc/passwd.md::passwd.md",
            "C:\\temp\\报告 表.csv::报告-表.csv",
            "季度🐹报表.md::季度报表.md",
            "a/b/../c.md::c.md",
            "...::ai-file.md",
            "::ai-file.md"})
    void neutralizesUnsafeFilenames(String caseValue) {
        String[] parts = caseValue.split("::");
        JsonNode result = execute(arguments(parts[0], "x"));

        assertTrue(result.path("success").asBoolean(), caseValue + " -> " + result.toString());
        String fileName = result.path("fileName").asString();
        assertEquals(parts[1], fileName);
        assertFalse(fileName.contains("/") || fileName.contains("\\"), fileName);
        assertFalse(result.path("filePath").asString().contains(".."), fileName);
    }

    @Test
    void keepsWrittenFileInsideProfileRoot() throws IOException {
        JsonNode result = execute(arguments("../../evil.md", "内容"));

        assertTrue(result.path("success").asBoolean());
        Path written = singleFile();
        assertTrue(written.startsWith(profile), written.toString());
        assertTrue(written.getFileName().toString().endsWith("-evil.md"), written.toString());
    }

    @Test
    void rejectsBlankOrOversizedContent() throws IOException {
        assertFalse(execute("{\"filename\":\"a.md\"}").path("success").asBoolean());
        assertFalse(execute("{\"filename\":\"a.md\",\"content\":\"   \"}").path("success").asBoolean());

        JsonNode oversized = execute(arguments("a.md", "字".repeat(200_001)));
        assertFalse(oversized.path("success").asBoolean());
        assertTrue(oversized.path("message").asString().contains("过长"), oversized.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsInvalidArgumentsJson() throws IOException {
        assertFalse(execute("not-json").path("success").asBoolean());
        assertEquals(List.of(), filesInProfile());
    }

    private static String arguments(String filename, String content) {
        return JSON.writeValueAsString(Map.of("filename", filename, "content", content));
    }

    private JsonNode execute(String argumentsJson) {
        JsonNode result = JSON.readTree(tool.execute(argumentsJson, CONTEXT));
        assertNotNull(result, "工具必须回 JSON");
        return result;
    }

    private Path singleFile() throws IOException {
        List<Path> files = filesInProfile();
        assertEquals(1, files.size(), "预期只落一个文件：" + files);
        return files.getFirst();
    }

    private List<Path> filesInProfile() throws IOException {
        if (!Files.isDirectory(profile)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(profile)) {
            return walk.filter(Files::isRegularFile).toList();
        }
    }
}
