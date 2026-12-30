package com.cangshu.framework.aspectj;

import com.cangshu.common.annotation.DataScope;
import com.cangshu.common.core.domain.BaseEntity;
import com.cangshu.common.core.domain.entity.SysRole;
import com.cangshu.common.core.domain.entity.SysUser;
import com.cangshu.common.core.domain.model.LoginUser;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.system.service.ISysDeptService;
import com.cangshu.system.service.ISysRoleService;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 数据权限切面：解析当前用户角色的数据范围，写入查询实体的
 * dataScopeDeptIds（null=无限制 / 空=恒假 / 非空=dept in）与 selfScope（仅本人）。
 */
@Slf4j
@Aspect
@Component
public class DataScopeAspect {

    /** 全部数据权限 */
    public static final String DATA_SCOPE_ALL = "1";

    /** 自定义数据权限 */
    public static final String DATA_SCOPE_CUSTOM = "2";

    /** 本部门数据权限 */
    public static final String DATA_SCOPE_DEPT = "3";

    /** 本部门及以下数据权限 */
    public static final String DATA_SCOPE_DEPT_AND_CHILD = "4";

    /** 仅本人数据权限 */
    public static final String DATA_SCOPE_SELF = "5";

    @Autowired
    private ISysRoleService roleService;

    @Autowired
    private ISysDeptService deptService;

    @Before("@annotation(controllerDataScope)")
    public void doBefore(JoinPoint point, DataScope controllerDataScope) {
        clearDataScope(point);
        handleDataScope(point);
    }

    /** 先清空，防止外部通过请求参数伪造数据范围 */
    private void clearDataScope(JoinPoint joinPoint) {
        for (Object arg : joinPoint.getArgs()) {
            if (arg instanceof BaseEntity entity) {
                entity.setDataScopeDeptIds(null);
                entity.setSelfScope(false);
            }
        }
    }

    private void handleDataScope(JoinPoint joinPoint) {
        LoginUser loginUser = currentLoginUser();
        if (loginUser == null || loginUser.getUser() == null) {
            return;
        }
        SysUser currentUser = loginUser.getUser();
        if (SecurityUtils.isAdmin(currentUser.getUserId())) {
            return;
        }
        BaseEntity entity = dataScopeEntity(joinPoint);
        if (entity == null) {
            return;
        }
        List<SysRole> roles = roleService.selectRolesByUser(currentUser.getUserId());
        if (roles.isEmpty()) {
            // 未分配角色：无任何数据可见
            entity.setDataScopeDeptIds(List.of());
            return;
        }
        Set<Long> deptIds = new LinkedHashSet<>();
        boolean self = false;
        for (SysRole role : roles) {
            String scope = role.getDataScope();
            if (DATA_SCOPE_ALL.equals(scope)) {
                // 任一角色为全部数据：不设限制
                entity.setDataScopeDeptIds(null);
                entity.setSelfScope(false);
                return;
            }
            if (DATA_SCOPE_CUSTOM.equals(scope)) {
                deptIds.addAll(roleService.selectRoleDeptIds(role.getRoleId()));
            } else if (DATA_SCOPE_DEPT.equals(scope)) {
                if (currentUser.getDeptId() != null) {
                    deptIds.add(currentUser.getDeptId());
                }
            } else if (DATA_SCOPE_DEPT_AND_CHILD.equals(scope)) {
                if (currentUser.getDeptId() != null) {
                    deptIds.add(currentUser.getDeptId());
                    deptIds.addAll(deptService.selectChildDeptIds(currentUser.getDeptId()));
                }
            } else if (DATA_SCOPE_SELF.equals(scope)) {
                self = true;
            }
        }
        if (deptIds.isEmpty() && !self) {
            // 角色未授予任何部门范围：无数据可见
            entity.setDataScopeDeptIds(List.of());
            return;
        }
        entity.setDataScopeDeptIds(List.copyOf(deptIds));
        entity.setSelfScope(self);
    }

    private BaseEntity dataScopeEntity(JoinPoint joinPoint) {
        for (Object arg : joinPoint.getArgs()) {
            if (arg instanceof BaseEntity entity) {
                return entity;
            }
        }
        return null;
    }

    private LoginUser currentLoginUser() {
        try {
            return SecurityUtils.getLoginUser();
        } catch (Exception e) {
            return null;
        }
    }
}