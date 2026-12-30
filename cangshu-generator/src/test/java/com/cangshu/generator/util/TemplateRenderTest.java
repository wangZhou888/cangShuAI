package com.cangshu.generator.util;

import com.cangshu.generator.config.GenConfig;
import com.cangshu.generator.domain.GenTable;
import com.cangshu.generator.domain.GenTableColumn;
import org.apache.velocity.VelocityContext;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模板渲染冒烟测试：保证 8 个模板可渲染且无未解析占位符。
 */
class TemplateRenderTest {

    @Test
    void renderCrud() {
        GenTable table = baseTable("crud");
        VelocityContext context = render(table, "crud");
        String domain = VelocityUtils.getTemplateCode("vm/java/domain.java.vm", context);
        String serviceImpl = VelocityUtils.getTemplateCode("vm/java/serviceImpl.java.vm", context);
        String vue = VelocityUtils.getTemplateCode("vm/vue/index.vue.vm", context);
        assertTrue(domain.contains("@NotBlank(message = \"学生姓名不能为空\")"));
        assertTrue(domain.contains("private String beginEnrollTime;"));
        assertTrue(serviceImpl.contains(".and(table.ENROLL_TIME.ge(entity.getBeginEnrollTime())"));
        assertTrue(serviceImpl.contains(".and(table.GENDER.eq(entity.getGender())"));
        assertTrue(vue.contains("dictOptions.sys_user_sex"));
    }

    @Test
    void renderTree() {
        GenTable table = baseTable("tree");
        VelocityContext context = render(table, "tree");
        String domain = VelocityUtils.getTemplateCode("vm/java/domain.java.vm", context);
        String controller = VelocityUtils.getTemplateCode("vm/java/controller.java.vm", context);
        String vue = VelocityUtils.getTemplateCode("vm/vue/index.vue.vm", context);
        assertTrue(domain.contains("private List<Student> children;"));
        assertTrue(controller.contains("toTable(studentService.selectStudentList(entity))"));
        assertTrue(vue.contains(":tree-props"));
        assertTrue(vue.contains("handleTree(res.data.rows)"));
    }

    private VelocityContext render(GenTable table, String tplCategory) {
        table.setTplCategory(tplCategory);
        VelocityInitializer.initVelocity();
        VelocityContext context = VelocityUtils.prepareContext(table);
        for (String template : VelocityUtils.getTemplateList(table).keySet()) {
            String code = VelocityUtils.getTemplateCode(template, context);
            assertFalse(code.contains("${"), "存在未解析占位符：" + template);
            assertFalse(code.contains("$!{"), "存在未解析占位符：" + template);
        }
        return context;
    }

    private GenTable baseTable(String tplCategory) {
        new GenConfig().setTablePrefix("cangshu_");
        GenTable table = new GenTable();
        table.setTableName("cangshu_student");
        table.setTableComment("学生表");
        table.setTplCategory(tplCategory);
        GenUtils.initTable(table, "admin");
        table.setModuleName("business");
        table.setBusinessName("student");
        table.setPackageName("com.cangshu.business");

        List<GenTableColumn> columns = new ArrayList<>();
        columns.add(column(table, "id", "bigint", "主键", "1", "1", "0"));
        columns.add(column(table, "student_name", "varchar(64)", "学生姓名", "0", "0", "1"));
        columns.add(column(table, "gender", "char(1)", "性别", "0", "0", "0"));
        columns.get(2).setDictType("sys_user_sex");
        columns.get(2).setHtmlType("select");
        columns.add(column(table, "birthday", "date", "出生日期", "0", "0", "0"));
        columns.add(column(table, "enroll_time", "datetime", "入学时间", "0", "0", "0"));
        columns.add(column(table, "score", "decimal(5,2)", "成绩", "0", "0", "0"));
        table.setColumns(columns);
        table.setPkColumn(columns.get(0));
        return table;
    }

    private GenTableColumn column(GenTable table, String name, String type, String comment,
                                  String isPk, String isIncrement, String isRequired) {
        GenTableColumn column = new GenTableColumn();
        column.setColumnName(name);
        column.setColumnType(type);
        column.setColumnComment(comment);
        column.setIsPk(isPk);
        column.setIsIncrement(isIncrement);
        column.setIsRequired(isRequired);
        GenUtils.initColumnField(column, table);
        return column;
    }
}