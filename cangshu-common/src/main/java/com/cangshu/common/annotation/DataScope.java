package com.cangshu.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 数据权限过滤注解：标注在 Service 查询方法上，方法首个参数必须是 BaseEntity 子类。
 * 切面将当前登录用户的角色数据范围写入实体的 dataScopeDeptIds / selfScope 字段，
 * 由查询逻辑转换为 MyBatis-Flex 的 IN 条件（天然防 SQL 注入）。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DataScope {

    /** 部门字段名（仅作说明用，条件由服务层按实体字段构造） */
    String deptColumn() default "dept_id";

    /** 用户字段名（仅作说明用，条件由服务层按实体字段构造） */
    String userColumn() default "user_id";
}