package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.service.AiFileStore;
import com.lowagie.text.pdf.PdfDictionary;
import com.lowagie.text.pdf.PdfName;
import com.lowagie.text.pdf.PdfObject;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * write_pdf_file 的产物是真的能打开的 PDF：生成后用 PdfReader 读回来核对，而不是只看返回 JSON。
 * <p>
 * 两条字体路径的验证强度不同，原因写在 {@link #assertEncodedText}：默认 CID 字体只能验到
 * 「结构 + 字体挂载 + 文本按双字节完整编码」，内嵌字体那条能读回真实文字（本机有中文字体时才跑）。
 * 两者共用同一套块渲染逻辑，只差 BaseFont，所以块结构的正确性由内嵌那条兜底。
 */
class WritePdfFileToolTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final AiToolContext CONTEXT =
            new AiToolContext(7L, "仓鼠", "127.0.0.1", "req-1", "conv-1");
    /** 内嵌字体验证要一份真实中文字体；仓库不带字体（Windows 字体不可再分发），本机没有就跳过 */
    private static final List<String> FONT_CANDIDATES = List.of(
            "C:/Windows/Fonts/msyh.ttc",
            "C:/Windows/Fonts/simhei.ttf",
            "C:/Windows/Fonts/Deng.ttf",
            "/usr/share/fonts/opentype/noto/NotoSansCJK-Regular.ttc",
            "/usr/share/fonts/truetype/wqy/wqy-zenhei.ttc");

    @TempDir
    private Path profile;

    private WritePdfFileTool tool;

    @BeforeEach
    void setUp() {
        tool = new WritePdfFileTool(new AiFileStore(profile.toString()), "");
    }

    @Test
    void writesPdfWithAllBlockTypes() throws IOException {
        JsonNode result = execute("""
                {"filename":"季度经营分析.pdf","blocks":[
                  {"type":"heading","level":1,"text":"季度经营分析"},
                  {"type":"paragraph","text":"第一段。\\n第二段。"},
                  {"type":"list","ordered":true,"items":["核对口径","补齐缺失月份"]},
                  {"type":"table","headers":["月份","销售额"],"rows":[["1月","120.5"],["2月","98"]]}
                ]}""");

        assertTrue(result.path("success").asBoolean(), result.toString());
        assertEquals("季度经营分析.pdf", result.path("fileName").asString());
        assertEquals("pdf", result.path("format").asString());
        assertEquals(4, result.path("blockCount").asInt());
        assertTrue(result.path("filePath").asString()
                        .matches("/profile/ai-files/\\d{4}/\\d{2}/\\d{2}/[\\w-]{22}-季度经营分析\\.pdf"),
                result.path("filePath").asString());
        Path written = singleFile();
        assertEquals(Files.size(written), result.path("sizeBytes").asInt());

        byte[] bytes = Files.readAllBytes(written);
        assertEncodedText(bytes, "季度经营分析");
        assertEncodedText(bytes, "第一段。");
        assertEncodedText(bytes, "第二段。");
        assertEncodedText(bytes, "1. 核对口径");
        assertEncodedText(bytes, "2. 补齐缺失月份");
        assertEncodedText(bytes, "月份");
        assertEncodedText(bytes, "销售额");
        assertEncodedText(bytes, "120.5");
    }

    @Test
    void writesUnorderedListAndMultiLevelHeadings() throws IOException {
        JsonNode result = execute("""
                {"filename":"说明.pdf","blocks":[
                  {"type":"heading","level":2,"text":"二级标题"},
                  {"type":"heading","level":6,"text":"六级标题"},
                  {"type":"list","items":["甲","乙"]}
                ]}""");

        assertTrue(result.path("success").asBoolean(), result.toString());
        byte[] bytes = Files.readAllBytes(singleFile());
        assertEncodedText(bytes, "二级标题");
        assertEncodedText(bytes, "六级标题");
        assertEncodedText(bytes, "• 甲");
        assertEncodedText(bytes, "• 乙");
    }

    /** 默认不内嵌字形，但必须挂上 PDF 标准的中文 CID 字体，否则阅读器无从替换中文字体 */
    @Test
    void usesCjkType0FontByDefault() throws IOException {
        execute("""
                {"filename":"字体.pdf","blocks":[{"type":"paragraph","text":"正文"}]}""");

        try (PdfReader reader = new PdfReader(Files.readAllBytes(singleFile()))) {
            boolean type0 = false;
            boolean descendant = false;
            for (int i = 1; i < reader.getXrefSize(); i++) {
                PdfObject object = reader.getPdfObject(i);
                if (!(object instanceof PdfDictionary dict)) {
                    continue;
                }
                if (PdfName.TYPE0.equals(dict.get(PdfName.SUBTYPE))
                        && new PdfName("UniGB-UCS2-H").equals(dict.get(PdfName.ENCODING))) {
                    type0 = true;
                }
                if (new PdfName("CIDFontType0").equals(dict.get(PdfName.SUBTYPE))
                        && new PdfName("STSong-Light").equals(dict.get(PdfName.BASEFONT))) {
                    descendant = true;
                }
            }
            assertTrue(type0, "默认应挂 UniGB-UCS2-H 编码的 Type0 中文字体");
            assertTrue(descendant, "Type0 下应有 STSong-Light 的 CIDFontType0 后代字体");
        }
    }

    @Test
    void repeatsTableHeaderOnEveryPage() throws IOException {
        List<List<String>> rows = IntStream.rangeClosed(1, 300)
                .mapToObj(i -> List.of("第" + i + "行", "值" + i)).toList();
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", "长表.pdf",
                "blocks", List.of(Map.of("type", "table", "headers", List.of("项目", "数值"), "rows", rows)))));

        assertTrue(result.path("success").asBoolean(), result.toString());
        byte[] bytes = Files.readAllBytes(singleFile());
        try (PdfReader reader = new PdfReader(bytes)) {
            assertTrue(reader.getNumberOfPages() >= 2, "300 行应该跨页");
            List<byte[]> secondPage = literals(reader.getPageContent(2));
            assertTrue(hasOperandOfLength(secondPage, "项目"), "跨页后表头应重复");
            assertTrue(hasOperandOfLength(secondPage, "数值"), "跨页后表头应重复");
        }
    }

    @Test
    void acceptsDoubleEncodedBlocks() throws IOException {
        String blocks = JSON.writeValueAsString(List.of(Map.of("type", "paragraph", "text", "正文")));
        JsonNode result = execute(JSON.writeValueAsString(Map.of("filename", "正文.pdf", "blocks", blocks)));

        assertTrue(result.path("success").asBoolean(), result.toString());
        assertEncodedText(Files.readAllBytes(singleFile()), "正文");
    }

    @Test
    void embedsConfiguredFontSoChineseRendersAnywhere() throws IOException {
        String font = FONT_CANDIDATES.stream().filter(path -> Files.isReadable(Path.of(path))).findFirst().orElse(null);
        Assumptions.assumeTrue(font != null, "本机没有中文字体文件，跳过内嵌字体验证");
        tool = new WritePdfFileTool(new AiFileStore(profile.toString()), font);

        JsonNode result = execute("""
                {"filename":"内嵌字体.pdf","blocks":[
                  {"type":"heading","text":"中文内嵌字形验证"},
                  {"type":"paragraph","text":"第一段。\\n第二段。"},
                  {"type":"table","headers":["月份"],"rows":[["1月"]]}
                ]}""");

        assertTrue(result.path("success").asBoolean(), result.toString());
        byte[] bytes = Files.readAllBytes(singleFile());
        String text = textOf(bytes);
        assertTrue(text.contains("中文内嵌字形验证"), text);
        assertTrue(text.contains("第一段。"), text);
        assertTrue(text.contains("第二段。"), text);
        assertTrue(text.contains("月份"), text);
        assertTrue(text.contains("1月"), text);
        assertTrue(hasEmbeddedFontFile(bytes), "配置字体后应内嵌字形（FontFile2/FontFile3）");
    }

    @Test
    void failsWithActionableMessageWhenConfiguredFontMissing() throws IOException {
        tool = new WritePdfFileTool(new AiFileStore(profile.toString()), profile.resolve("没有这个字体.ttf").toString());

        JsonNode result = execute("""
                {"filename":"x.pdf","blocks":[{"type":"paragraph","text":"正文"}]}""");

        assertFalse(result.path("success").asBoolean());
        assertTrue(result.path("message").asString().contains("字体加载失败"), result.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @ParameterizedTest
    @ValueSource(strings = {"报告.docx", "报告.xlsx", "报告.md", "报告", "报告."})
    void rejectsNonPdfFilename(String filename) throws IOException {
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", filename, "blocks", List.of(Map.of("type", "paragraph", "text", "正文")))));

        assertFalse(result.path("success").asBoolean());
        assertTrue(result.path("message").asString().contains("pdf"), result.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void requiresBlocks() throws IOException {
        JsonNode missing = execute("{\"filename\":\"x.pdf\"}");
        JsonNode empty = execute("{\"filename\":\"x.pdf\",\"blocks\":[]}");
        JsonNode notArray = execute("{\"filename\":\"x.pdf\",\"blocks\":\"不是数组\"}");

        assertTrue(missing.path("message").asString().contains("blocks"), missing.toString());
        assertTrue(empty.path("message").asString().contains("blocks"), empty.toString());
        assertTrue(notArray.path("message").asString().contains("blocks"), notArray.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsBadStructureWithChineseHint() throws IOException {
        JsonNode unknownType = execute("""
                {"filename":"x.pdf","blocks":[{"type":"image","text":"图"}]}""");
        JsonNode badRow = execute("""
                {"filename":"x.pdf","blocks":[{"type":"table","rows":["一维数组"]}]}""");
        JsonNode blankParagraph = execute("""
                {"filename":"x.pdf","blocks":[{"type":"paragraph","text":"  "}]}""");

        assertTrue(unknownType.path("message").asString().contains("不支持的块类型"), unknownType.toString());
        assertTrue(badRow.path("message").asString().contains("必须是数组"), badRow.toString());
        assertTrue(blankParagraph.path("message").asString().contains("缺少 text"), blankParagraph.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsOversizeTable() throws IOException {
        List<List<String>> rows = IntStream.rangeClosed(1, 501).mapToObj(i -> List.of("行" + i)).toList();
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", "大表.pdf", "blocks", List.of(Map.of("type", "table", "rows", rows)))));

        assertFalse(result.path("success").asBoolean());
        assertTrue(result.path("message").asString().contains("行数超过上限"), result.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsInvalidArgumentsJson() throws IOException {
        JsonNode result = execute("{不是 JSON");

        assertFalse(result.path("success").asBoolean());
        assertTrue(result.path("message").asString().contains("合法 JSON"), result.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void keepsTraversalFilenamesInsideProfileRoot() throws IOException {
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", "../../evil.pdf", "blocks", List.of(Map.of("type", "paragraph", "text", "x")))));

        assertTrue(result.path("success").asBoolean(), result.toString());
        assertEquals("evil.pdf", result.path("fileName").asString());
        Path written = singleFile();
        assertTrue(written.startsWith(profile), written.toString());
        assertFalse(result.path("filePath").asString().contains(".."));
    }

    /**
     * 默认 CID 字体（UniGB-UCS2-H）下每个字符固定编码成 2 字节，这里核对内容流里存在整段文本对应的
     * 双字节操作数——能验出「文本被截断/丢块/没写进去」。为什么不直接读回文字：OpenPDF 1.3.27 的
     * 解析器不支持 CID 解码（PdfEncodings 去 fonts/cmaps/ 找反向 CMap，而 jar 把 cmap 放在 fonts/），
     * 读回来是空串。真实文字身份由内嵌字体那条用例核对。
     */
    private static void assertEncodedText(byte[] pdf, String text) throws IOException {
        try (PdfReader reader = new PdfReader(pdf)) {
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                if (hasOperandOfLength(literals(reader.getPageContent(page)), text)) {
                    return;
                }
            }
        }
        throw new AssertionError("内容流里没有【" + text + "】对应的双字节文本");
    }

    private static boolean hasOperandOfLength(List<byte[]> operands, String text) {
        int expected = text.length() * 2;
        return operands.stream().anyMatch(operand -> operand.length == expected);
    }

    /** 扫出内容流里所有 (...) 字面串并按 PDF 规则反转义 */
    private static List<byte[]> literals(byte[] content) {
        List<byte[]> result = new ArrayList<>();
        for (int i = 0; i < content.length; i++) {
            if (content[i] != '(') {
                continue;
            }
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            int depth = 1;
            int j = i + 1;
            while (j < content.length && depth > 0) {
                byte b = content[j];
                if (b == '\\' && j + 1 < content.length) {
                    byte next = content[++j];
                    switch (next) {
                        case 'n' -> out.write('\n');
                        case 'r' -> out.write('\r');
                        case 't' -> out.write('\t');
                        case 'b' -> out.write('\b');
                        case 'f' -> out.write('\f');
                        default -> out.write(next);
                    }
                } else if (b == '(') {
                    depth++;
                    out.write(b);
                } else if (b == ')') {
                    depth--;
                    if (depth > 0) {
                        out.write(b);
                    }
                } else {
                    out.write(b);
                }
                j++;
            }
            result.add(out.toByteArray());
            i = j;
        }
        return result;
    }

    private static String textOf(byte[] bytes) throws IOException {
        try (PdfReader reader = new PdfReader(bytes)) {
            PdfTextExtractor extractor = new PdfTextExtractor(reader);
            StringBuilder text = new StringBuilder();
            for (int page = 1; page <= reader.getNumberOfPages(); page++) {
                text.append(extractor.getTextFromPage(page)).append('\n');
            }
            return text.toString();
        }
    }

    private static boolean hasEmbeddedFontFile(byte[] bytes) throws IOException {
        try (PdfReader reader = new PdfReader(bytes)) {
            for (int i = 1; i < reader.getXrefSize(); i++) {
                PdfObject object = reader.getPdfObject(i);
                if (object instanceof PdfDictionary dict
                        && (dict.get(PdfName.FONTFILE2) != null || dict.get(PdfName.FONTFILE3) != null)) {
                    return true;
                }
            }
            return false;
        }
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