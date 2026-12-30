package com.cangshu.common.utils;

import com.cangshu.common.annotation.Excel;
import com.cangshu.common.core.text.Convert;
import com.cangshu.common.exception.ServiceException;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/**
 * Excel 导入导出工具（POI 6，注解驱动）。
 * 导出：{@link Excel} 注解字段自动映射表头、排序、字典与日期格式化。
 * 导入：按表头名称匹配字段，逐行转换类型并收集校验错误。
 */
public class ExcelUtil<T> {

    public static final String XLSX_CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private static volatile ExcelDictHandler dictHandler;

    /** 字段元数据（JDK 25 record） */
    private record FieldMeta(Field field, Excel excel) {
    }

    private final Class<T> clazz;
    private final List<FieldMeta> exportFields = new ArrayList<>();
    private final List<FieldMeta> allFields = new ArrayList<>();

    public ExcelUtil(Class<T> clazz) {
        this.clazz = clazz;
        init();
    }

    /** 注册字典翻译实现（框架启动时调用一次） */
    public static void setDictHandler(ExcelDictHandler handler) {
        dictHandler = handler;
    }

    private void init() {
        List<FieldMeta> metas = new ArrayList<>();
        for (Class<?> current = clazz; current != null && current != Object.class; current = current.getSuperclass()) {
            for (Field field : current.getDeclaredFields()) {
                Excel excel = field.getAnnotation(Excel.class);
                if (excel != null) {
                    field.setAccessible(true);
                    metas.add(new FieldMeta(field, excel));
                }
            }
        }
        metas.sort(Comparator.comparingInt(meta -> meta.excel().sort()));
        allFields.addAll(metas);
        exportFields.addAll(metas.stream()
                .filter(meta -> meta.excel().type() != Excel.Type.ALL ? meta.excel().type() == Excel.Type.EXPORT : true)
                .toList());
    }

    /** 导出 Excel 到响应流 */
    public void exportExcel(HttpServletResponse response, List<T> list, String sheetName) {
        try (Workbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet(sheetName);
            CellStyle headerStyle = buildHeaderStyle(workbook);
            // 表头
            Row headerRow = sheet.createRow(0);
            for (int i = 0; i < exportFields.size(); i++) {
                FieldMeta meta = exportFields.get(i);
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(meta.excel().name());
                cell.setCellStyle(headerStyle);
                sheet.setColumnWidth(i, Math.max(meta.excel().width(), 8) * 256);
            }
            // 数据
            if (list != null) {
                int rowIndex = 1;
                for (T entity : list) {
                    Row row = sheet.createRow(rowIndex++);
                    for (int i = 0; i < exportFields.size(); i++) {
                        FieldMeta meta = exportFields.get(i);
                        Object value = meta.field().get(entity);
                        row.createCell(i).setCellValue(convertForExport(value, meta.excel()));
                    }
                }
            }
            String fileName = URLEncoder.encode(sheetName + "_" + System.currentTimeMillis() + ".xlsx", StandardCharsets.UTF_8);
            response.setContentType(XLSX_CONTENT_TYPE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + fileName);
            workbook.write(response.getOutputStream());
        } catch (IOException e) {
            throw new ServiceException("导出 Excel 失败：" + e.getMessage(), e);
        } catch (IllegalAccessException e) {
            throw new ServiceException("导出字段访问失败：" + e.getMessage(), e);
        }
    }

    /** 导入 Excel（titleNum 为表头所在行，从 0 开始） */
    public List<T> importExcel(InputStream inputStream, int titleNum) {
        try (Workbook workbook = WorkbookFactory.create(inputStream)) {
            return importExcel(workbook.getSheetAt(0), titleNum);
        } catch (IOException e) {
            throw new ServiceException("读取 Excel 失败：" + e.getMessage(), e);
        }
    }

    public List<T> importExcel(MultipartFile file, int titleNum) {
        try (InputStream inputStream = file.getInputStream()) {
            return importExcel(inputStream, titleNum);
        } catch (IOException e) {
            throw new ServiceException("读取 Excel 失败：" + e.getMessage(), e);
        }
    }

    private List<T> importExcel(Sheet sheet, int titleNum) {
        // 表头 -> 列下标
        Row titleRow = sheet.getRow(titleNum);
        if (titleRow == null) {
            throw new ServiceException("未找到表头行");
        }
        DataFormatter formatter = new DataFormatter();
        List<FieldMeta> importFields = allFields.stream()
                .filter(meta -> meta.excel().type() == Excel.Type.ALL)
                .toList();
        java.util.Map<Integer, FieldMeta> columnMapping = new java.util.HashMap<>();
        for (int i = titleRow.getFirstCellNum(); i < titleRow.getLastCellNum(); i++) {
            Cell cell = titleRow.getCell(i);
            if (cell == null) {
                continue;
            }
            String header = formatter.formatCellValue(cell).trim();
            for (FieldMeta meta : importFields) {
                if (meta.excel().name().equals(header)) {
                    columnMapping.put(i, meta);
                    break;
                }
            }
        }
        if (columnMapping.isEmpty()) {
            throw new ServiceException("表头与模板不匹配");
        }
        List<T> result = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int rowIndex = titleNum + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
            Row row = sheet.getRow(rowIndex);
            if (row == null || isBlankRow(row, formatter)) {
                continue;
            }
            try {
                result.add(convertRow(row, formatter, columnMapping));
            } catch (ServiceException e) {
                errors.add("第" + (rowIndex + 1) + "行：" + e.getMessage());
            } catch (ReflectiveOperationException | RuntimeException e) {
                errors.add("第" + (rowIndex + 1) + "行：解析失败");
            }
        }
        if (!errors.isEmpty()) {
            throw new ServiceException(String.join("；", errors));
        }
        return result;
    }

    private T convertRow(Row row, DataFormatter formatter, java.util.Map<Integer, FieldMeta> mapping)
            throws ReflectiveOperationException {
        T entity = clazz.getDeclaredConstructor().newInstance();
        for (var entry : mapping.entrySet()) {
            FieldMeta meta = entry.getValue();
            Cell cell = row.getCell(entry.getKey());
            String raw = cell == null ? "" : formatter.formatCellValue(cell).trim();
            Excel excel = meta.excel();
            if (StringUtils.isBlank(raw)) {
                if (excel.required()) {
                    throw new ServiceException(excel.name() + "不能为空");
                }
                continue;
            }
            String value = raw;
            if (StringUtils.isNotBlank(excel.readConverterExp())) {
                value = Convert.fromConverterExp(raw, excel.readConverterExp(), excel.separator());
            }
            if (StringUtils.isNotBlank(excel.dictType()) && dictHandler != null) {
                value = dictHandler.toValue(excel.dictType(), raw);
            }
            Object converted = Convert.convertByType(value, meta.field().getType(), excel.dateFormat());
            meta.field().set(entity, converted);
        }
        return entity;
    }

    private boolean isBlankRow(Row row, DataFormatter formatter) {
        for (int i = row.getFirstCellNum(); i < row.getLastCellNum(); i++) {
            Cell cell = row.getCell(i);
            if (cell != null && StringUtils.isNotBlank(formatter.formatCellValue(cell))) {
                return false;
            }
        }
        return true;
    }

    private CellStyle buildHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        return style;
    }

    private String convertForExport(Object value, Excel excel) {
        if (value == null) {
            return "";
        }
        if (value instanceof LocalDateTime dateTime) {
            return StringUtils.isNotBlank(excel.dateFormat())
                    ? DateUtils.format(dateTime, excel.dateFormat())
                    : DateUtils.format(dateTime);
        }
        if (value instanceof LocalDate date) {
            return DateUtils.format(date);
        }
        if (value instanceof Date date) {
            LocalDateTime dateTime = DateUtils.toLocalDateTime(date);
            return StringUtils.isNotBlank(excel.dateFormat())
                    ? DateUtils.format(dateTime, excel.dateFormat())
                    : DateUtils.format(dateTime);
        }
        if (value instanceof BigDecimal decimal) {
            return decimal.toPlainString();
        }
        String str = String.valueOf(value);
        if (StringUtils.isNotBlank(excel.readConverterExp())) {
            return Convert.toConverterExp(str, excel.readConverterExp(), excel.separator());
        }
        if (StringUtils.isNotBlank(excel.dictType()) && dictHandler != null) {
            String label = dictHandler.toLabel(excel.dictType(), str);
            if (StringUtils.isNotBlank(label)) {
                return label;
            }
        }
        return str;
    }
}