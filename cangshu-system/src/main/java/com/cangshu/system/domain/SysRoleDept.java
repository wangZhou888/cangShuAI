package com.cangshu.system.domain;

import com.mybatisflex.annotation.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * 角色与部门关联（数据权限）sys_role_dept（联合主键，不做单主键映射）。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(value = "sys_role_dept", mapperGenerateEnable = false)
public class SysRoleDept implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long roleId;

    private Long deptId;
}