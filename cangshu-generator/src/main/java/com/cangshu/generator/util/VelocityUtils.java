package com.cangshu.generator.util;

import com.cangshu.common.constant.GenConstants;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.generator.domain.GenTable;
import com.cangshu.generator.domain.GenTableColumn;
import org.apache.velocity.VelocityContext;
import org.apache.velocity.app.Velocity;

import java.io.StringWriter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * Velocity 模板上下文与模板清单。
 */
public final class VelocityUtils {

    private static final String TEMPLATE_DOMAIN = "vm/java/domain.java.vm";
    private static final String TEMPLATE_MAPPER = "vm/java/mapper.java.vm";
    private static final String TEMPLATE_SERVICE = "vm/java/service.java.vm";
    private static final String TEMPLATE_SERVICE_IMPL = "vm/java/serviceImpl.java.vm";
    private static final String TEMPLATE_CONTROLLER = "vm/java/controller.java.vm";
    private static final String TEMPLATE_VUE_API = "vm/vue/api.js.vm";
    private static final String TEMPLATE_VUE_INDEX = "vm/vue/index.vue.vm";
    private static final String TEMPLATE_SQL = "vm/sql/sql.vm";
    private static final Pattern CONTROL_CHARACTERS = Pattern.compile("[\\r\\n\\t]+");

    private VelocityUtils() {
    }

    /** 模板 -> 生成文件相对路径 */
    public static Map<String, String> getTemplateList(GenTable table) {
        String packagePath = table.getPackageName().replace('.', '/');
        String className = table.getClassName();
        Map<String, String> templates = new LinkedHashMap<>();
        templates.put(TEMPLATE_DOMAIN, "main/java/%s/domain/%s.java".formatted(packagePath, className));
        templates.put(TEMPLATE_MAPPER, "main/java/%s/mapper/%sMapper.java".formatted(packagePath, className));
        templates.put(TEMPLATE_SERVICE, "main/java/%s/service/I%sService.java".formatted(packagePath, className));
        templates.put(TEMPLATE_SERVICE_IMPL, "main/java/%s/service/impl/%sServiceImpl.java".formatted(packagePath, className));
        templates.put(TEMPLATE_CONTROLLER, "main/java/%s/controller/%sController.java".formatted(packagePath, className));
        templates.put(TEMPLATE_VUE_API, "vue/api.js");
        templates.put(TEMPLATE_VUE_INDEX, "vue/index.vue");
        templates.put(TEMPLATE_SQL, "sql/%s.sql".formatted(table.getBusinessName()));
        return templates;
    }

    /** 构建模板上下文 */
    public static VelocityContext prepareContext(GenTable table) {
        VelocityContext context = new VelocityContext();
        List<GenTableColumn> columns = table.getColumns() == null ? List.of() : table.getColumns();
        GenTableColumn pkColumn = table.getPkColumn();
        if (pkColumn == null) {
            throw new ServiceException("表[" + table.getTableName() + "]未配置主键，无法生成代码");
        }

        context.put("tplCategory", StringUtils.defaultString(table.getTplCategory(), GenConstants.TPL_CRUD));
        context.put("tableName", table.getTableName());
        context.put("tableComment", sanitize(table.getTableComment(), table.getTableName()));
        context.put("subTableName", StringUtils.defaultString(table.getSubTableName()));
        context.put("subTableFkName", StringUtils.defaultString(table.getSubTableFkName()));
        context.put("ClassName", table.getClassName());
        context.put("className", StringUtils.uncapitalize(table.getClassName()));
        context.put("moduleName", table.getModuleName());
        context.put("businessName", table.getBusinessName());
        context.put("functionName", sanitize(table.getFunctionName(), "数据"));
        context.put("functionAuthor", StringUtils.defaultString(table.getFunctionAuthor()));
        context.put("packageName", table.getPackageName());
        context.put("packagePath", table.getPackageName().replace('.', '/'));
        context.put("permissionPrefix", table.getModuleName() + ":" + table.getBusinessName());

        List<Map<String, Object>> columnViews = columns.stream().map(VelocityUtils::toColumnView).toList();
        context.put("columns", columnViews);
        context.put("pkColumn", toColumnView(pkColumn));
        context.put("hasQuery", columnViews.stream().anyMatch(c -> Boolean.TRUE.equals(c.get("isQuery"))));
        context.put("hasDict", columnViews.stream().anyMatch(c -> StringUtils.isNotBlank((String) c.get("dictType"))));
        context.put("hasBetweenQuery", columnViews.stream()
                .anyMatch(c -> Boolean.TRUE.equals(c.get("isQuery")) && GenConstants.QUERY_BETWEEN.equals(c.get("queryType"))));
        context.put("importList", buildImportList(columns, pkColumn));
        return context;
    }

    /** 渲染单个模板 */
    public static String getTemplateCode(String template, VelocityContext context) {
        StringWriter writer = new StringWriter();
        try {
            Velocity.getTemplate(template, "UTF-8").merge(context, writer);
        } catch (Exception e) {
            throw new ServiceException("模板[" + template + "]渲染失败：" + e.getMessage(), e);
        }
        return writer.toString();
    }

    private static Map<String, Object> toColumnView(GenTableColumn column) {
        Map<String, Object> view = new HashMap<>();
        String javaField = column.getJavaField();
        view.put("columnName", column.getColumnName());
        view.put("columnUpper", StringUtils.upperCase(column.getColumnName()));
        view.put("javaField", javaField);
        view.put("fieldCap", StringUtils.capitalize(javaField));
        view.put("javaType", column.getJavaType());
        view.put("comment", sanitize(column.getColumnComment(), column.getColumnName()));
        view.put("htmlType", StringUtils.defaultString(column.getHtmlType(), GenConstants.HTML_INPUT));
        view.put("queryType", StringUtils.defaultString(column.getQueryType(), GenConstants.QUERY_EQ));
        view.put("dictType", StringUtils.defaultString(column.getDictType()));
        view.put("isPk", "1".equals(column.getIsPk()));
        view.put("isIncrement", "1".equals(column.getIsIncrement()));
        view.put("isRequired", "1".equals(column.getIsRequired()));
        view.put("isInsert", "1".equals(column.getIsInsert()));
        view.put("isEdit", "1".equals(column.getIsEdit()));
        view.put("isList", "1".equals(column.getIsList()));
        view.put("isQuery", "1".equals(column.getIsQuery()));
        return view;
    }

    private static Set<String> buildImportList(List<GenTableColumn> columns, GenTableColumn pkColumn) {
        Set<String> imports = new TreeSet<>();
        for (GenTableColumn column : columns) {
            addTypeImport(imports, column.getJavaType());
            if ("1".equals(column.getIsRequired()) && !"1".equals(column.getIsPk())) {
                imports.add(GenConstants.TYPE_STRING.equals(column.getJavaType())
                        ? "jakarta.validation.constraints.NotBlank"
                        : "jakarta.validation.constraints.NotNull");
            }
        }
        addTypeImport(imports, pkColumn.getJavaType());
        return imports;
    }

    // P3C 2.1.1 不识别箭头 switch 的 default 分支。
    @SuppressWarnings("PMD.SwitchStatementRule")
    private static void addTypeImport(Set<String> imports, String javaType) {
        switch (StringUtils.defaultString(javaType)) {
            case GenConstants.TYPE_DATETIME -> imports.add("java.time.LocalDateTime");
            case GenConstants.TYPE_DATE -> imports.add("java.time.LocalDate");
            case GenConstants.TYPE_BIGDECIMAL -> imports.add("java.math.BigDecimal");
            default -> {
            }
        }
    }

    /** 去掉会破坏 Java/JS 字符串的字符 */
    private static String sanitize(String text, String fallback) {
        if (StringUtils.isBlank(text)) {
            return fallback;
        }
        String sanitized = text.replace("\\", "").replace("\"", " ");
        return CONTROL_CHARACTERS.matcher(sanitized).replaceAll(" ").trim();
    }
}