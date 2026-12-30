package com.cangshu.ai.gateway.tool;

import com.cangshu.ai.gateway.tool.service.AiFileStore;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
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
 * write_office_file 的产物是真的能被 Office 打开的文件：生成后用 POI 重新读回来核对内容，
 * 而不是只看返回 JSON——OOXML 写坏了照样能落盘，只有读回来才验得出。
 */
class WriteOfficeFileToolTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final AiToolContext CONTEXT =
            new AiToolContext(7L, "仓鼠", "127.0.0.1", "req-1", "conv-1");

    @TempDir
    private Path profile;

    private WriteOfficeFileTool tool;

    @BeforeEach
    void setUp() {
        tool = new WriteOfficeFileTool(new AiFileStore(profile.toString()));
    }

    @Test
    void writesReadableWordDocument() throws IOException {
        JsonNode result = execute("""
                {"filename":"季度经营分析.docx","blocks":[
                  {"type":"heading","level":1,"text":"季度经营分析"},
                  {"type":"paragraph","text":"第一段。\\n第二段。"},
                  {"type":"list","ordered":true,"items":["核对口径","补齐缺失月份"]},
                  {"type":"table","headers":["月份","销售额"],"rows":[["1月","120.5"],["2月","98"]]}
                ]}""");

        assertTrue(result.path("success").asBoolean(), result.toString());
        assertEquals("季度经营分析.docx", result.path("fileName").asString());
        assertEquals("docx", result.path("format").asString());
        assertEquals(4, result.path("blockCount").asInt());
        assertTrue(result.path("filePath").asString().startsWith("/profile/ai-files/"));

        Path written = singleFile();
        assertEquals(Files.size(written), result.path("sizeBytes").asInt());
        try (InputStream in = Files.newInputStream(written); XWPFDocument document = new XWPFDocument(in)) {
            List<String> texts = document.getParagraphs().stream().map(XWPFParagraph::getText).toList();
            assertTrue(texts.contains("季度经营分析"), texts.toString());
            // run 里的换行落成 Word 的 break，读回来仍是换行
            assertTrue(texts.contains("第一段。\n第二段。"), texts.toString());
            assertTrue(texts.contains("1. 核对口径"), texts.toString());
            assertTrue(texts.contains("2. 补齐缺失月份"), texts.toString());

            XWPFParagraph heading = document.getParagraphs().stream()
                    .filter(p -> "季度经营分析".equals(p.getText())).findFirst().orElseThrow();
            assertTrue(heading.getRuns().getFirst().isBold());
            assertEquals(22, heading.getRuns().getFirst().getFontSize());

            assertEquals(1, document.getTables().size());
            XWPFTable table = document.getTables().getFirst();
            assertEquals(3, table.getNumberOfRows());
            assertEquals("月份", table.getRow(0).getCell(0).getText());
            assertEquals("120.5", table.getRow(1).getCell(1).getText());
            assertEquals("98", table.getRow(2).getCell(1).getText());
            assertTrue(table.getRow(0).getCell(0).getParagraphs().getFirst().getRuns().getFirst().isBold());
        }
    }

    @Test
    void writesReadableExcelWorkbook() throws IOException {
        JsonNode result = execute("""
                {"filename":"销售明细.xlsx","sheets":[
                  {"name":"明细","headers":["月份","销售额","编号"],
                   "rows":[["1月","120.5","01"],["2月","98","110101199001011234"]]}
                ]}""");

        assertTrue(result.path("success").asBoolean(), result.toString());
        assertEquals("销售明细.xlsx", result.path("fileName").asString());
        assertEquals("xlsx", result.path("format").asString());
        assertEquals(1, result.path("sheetCount").asInt());
        assertEquals(2, result.path("rowCount").asInt());

        try (InputStream in = Files.newInputStream(singleFile()); XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            assertEquals(1, workbook.getNumberOfSheets());
            Sheet sheet = workbook.getSheetAt(0);
            assertEquals("明细", sheet.getSheetName());
            assertNotNull(sheet.getPaneInformation(), "表头应冻结");

            Cell header = sheet.getRow(0).getCell(0);
            assertEquals("月份", header.getStringCellValue());
            assertTrue(workbook.getFontAt(header.getCellStyle().getFontIndex()).getBold());

            Cell amount = sheet.getRow(1).getCell(1);
            assertEquals(CellType.NUMERIC, amount.getCellType(), "普通数字应存成数值便于求和");
            assertEquals(120.5, amount.getNumericCellValue());
            // 前导零与超 15 位长编号必须保持文本，否则 01 变 1、身份证丢精度
            assertEquals(CellType.STRING, sheet.getRow(1).getCell(2).getCellType());
            assertEquals("01", sheet.getRow(1).getCell(2).getStringCellValue());
            assertEquals(CellType.STRING, sheet.getRow(2).getCell(2).getCellType());
            assertEquals("110101199001011234", sheet.getRow(2).getCell(2).getStringCellValue());
            assertTrue(sheet.getColumnWidth(0) > 0);
        }
    }

    @Test
    void sanitizesAndDeduplicatesSheetNames() throws IOException {
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", "多表.xlsx",
                "sheets", List.of(
                        Map.of("name", "明细/2026:Q1*", "rows", List.of(List.of("a"))),
                        Map.of("name", "明细2026Q1", "rows", List.of(List.of("b"))),
                        Map.of("rows", List.of(List.of("c")))))));

        assertTrue(result.path("success").asBoolean(), result.toString());
        try (InputStream in = Files.newInputStream(singleFile()); XSSFWorkbook workbook = new XSSFWorkbook(in)) {
            assertEquals(List.of("明细2026Q1", "明细2026Q1-2", "Sheet3"),
                    IntStream.range(0, workbook.getNumberOfSheets())
                            .mapToObj(i -> workbook.getSheetName(i)).toList());
        }
    }

    @Test
    void acceptsDoubleEncodedBlocksJsonString() throws IOException {
        String blocks = JSON.writeValueAsString(List.of(Map.of("type", "paragraph", "text", "正文")));
        JsonNode result = execute(JSON.writeValueAsString(Map.of("filename", "a.docx", "blocks", blocks)));

        assertTrue(result.path("success").asBoolean(), result.toString());
        try (InputStream in = Files.newInputStream(singleFile()); XWPFDocument document = new XWPFDocument(in)) {
            assertEquals(List.of("正文"), document.getParagraphs().stream().map(XWPFParagraph::getText).toList());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"报告.md", "报告.doc", "报告.xls", "报告", "报告.html"})
    void rejectsNonOfficeFilenames(String filename) throws IOException {
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", filename, "blocks", List.of(Map.of("type", "paragraph", "text", "x")))));

        assertFalse(result.path("success").asBoolean());
        assertTrue(result.path("message").asString().contains("docx"), result.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsMissingContent() throws IOException {
        JsonNode word = execute("{\"filename\":\"a.docx\"}");
        assertFalse(word.path("success").asBoolean());
        assertTrue(word.path("message").asString().contains("blocks"), word.toString());

        JsonNode excel = execute("{\"filename\":\"a.xlsx\"}");
        assertFalse(excel.path("success").asBoolean());
        assertTrue(excel.path("message").asString().contains("sheets"), excel.toString());

        JsonNode emptySheet = execute(JSON.writeValueAsString(Map.of(
                "filename", "a.xlsx", "sheets", List.of(Map.of("name", "空表", "rows", List.of())))));
        assertFalse(emptySheet.path("success").asBoolean());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsBadStructureWithActionableMessage() throws IOException {
        JsonNode unknownType = execute(JSON.writeValueAsString(Map.of(
                "filename", "a.docx", "blocks", List.of(Map.of("type", "image", "text", "x")))));
        assertFalse(unknownType.path("success").asBoolean());
        assertTrue(unknownType.path("message").asString().contains("不支持的块类型"), unknownType.toString());

        JsonNode badRow = execute(JSON.writeValueAsString(Map.of(
                "filename", "a.docx",
                "blocks", List.of(Map.of("type", "table", "rows", List.of("不是数组"))))));
        assertFalse(badRow.path("success").asBoolean());
        assertTrue(badRow.path("message").asString().contains("必须是数组"), badRow.toString());

        JsonNode blankParagraph = execute(JSON.writeValueAsString(Map.of(
                "filename", "a.docx", "blocks", List.of(Map.of("type", "paragraph")))));
        assertFalse(blankParagraph.path("success").asBoolean());
        assertTrue(blankParagraph.path("message").asString().contains("缺少 text"), blankParagraph.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void rejectsOversizedContent() throws IOException {
        List<List<String>> tooManyRows = IntStream.range(0, 501)
                .mapToObj(i -> List.of("行" + i)).toList();
        JsonNode word = execute(JSON.writeValueAsString(Map.of(
                "filename", "a.docx", "blocks", List.of(Map.of("type", "table", "rows", tooManyRows)))));
        assertFalse(word.path("success").asBoolean());
        assertTrue(word.path("message").asString().contains("行数超过上限"), word.toString());

        List<Map<String, Object>> tooManySheets = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            tooManySheets.add(Map.of("name", "表" + i, "rows", List.of(List.of("x"))));
        }
        JsonNode excel = execute(JSON.writeValueAsString(Map.of("filename", "a.xlsx", "sheets", tooManySheets)));
        assertFalse(excel.path("success").asBoolean());
        assertTrue(excel.path("message").asString().contains("工作表数量超过上限"), excel.toString());
        assertEquals(List.of(), filesInProfile());
    }

    @Test
    void keepsTraversalFilenamesInsideProfileRoot() throws IOException {
        JsonNode result = execute(JSON.writeValueAsString(Map.of(
                "filename", "../../evil.docx", "blocks", List.of(Map.of("type", "paragraph", "text", "x")))));

        assertTrue(result.path("success").asBoolean());
        assertEquals("evil.docx", result.path("fileName").asString());
        Path written = singleFile();
        assertTrue(written.startsWith(profile), written.toString());
        assertFalse(result.path("filePath").asString().contains(".."));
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
