package com.cangshu.system.service.impl;

import com.cangshu.common.core.domain.entity.SysMenu;
import com.cangshu.common.exception.ServiceException;
import com.cangshu.common.utils.AuditUtils;
import com.cangshu.common.utils.SecurityUtils;
import com.cangshu.common.utils.StringUtils;
import com.cangshu.common.utils.TreeUtils;
import com.cangshu.system.domain.SysRoleMenu;
import com.cangshu.system.domain.table.SysRoleMenuTableDef;
import com.cangshu.system.domain.table.SysUserRoleTableDef;
import com.cangshu.common.core.domain.entity.table.SysMenuTableDef;
import com.cangshu.system.mapper.SysMenuMapper;
import com.cangshu.system.mapper.SysRoleMenuMapper;
import com.cangshu.system.service.ISysMenuService;
import com.mybatisflex.core.query.QueryCondition;
import com.mybatisflex.core.query.QueryWrapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 菜单业务实现。
 */
@Service
public class SysMenuServiceImpl implements ISysMenuService {

    @Autowired
    private SysMenuMapper menuMapper;

    @Autowired
    private SysRoleMenuMapper roleMenuMapper;

    @Override
    public List<SysMenu> selectMenuList(SysMenu menu, Long userId) {
        QueryWrapper query = buildQuery(menu);
        if (userId != null && !SecurityUtils.isAdmin(userId)) {
            QueryCondition visible = userMenuCondition(userId);
            if (visible != null) {
                query.and(visible);
            }
        }
        query.orderBy(SysMenuTableDef.SYS_MENU.PARENT_ID, true);
        query.orderBy(SysMenuTableDef.SYS_MENU.ORDER_NUM, true);
        return menuMapper.selectListByQuery(query);
    }

    @Override
    public List<SysMenu> selectMenuListByUserId(SysMenu menu, Long userId) {
        return selectMenuList(menu, userId);
    }

    @Override
    public Set<String> selectMenuPermsByUserId(Long userId) {
        if (SecurityUtils.isAdmin(userId)) {
            return Set.of("*:*:*");
        }
        List<SysMenu> menus = menuMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(SysMenuTableDef.SYS_MENU.PERMS.isNotNull())
                        .and(SysMenuTableDef.SYS_MENU.PERMS.ne(""))
                        .and(userMenuCondition(userId)));
        return collectPerms(menus);
    }

    @Override
    public Set<String> selectMenuPermsByRoleId(Long roleId) {
        SysRoleMenuTableDef roleMenu = SysRoleMenuTableDef.SYS_ROLE_MENU;
        List<SysMenu> menus = menuMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(SysMenuTableDef.SYS_MENU.PERMS.isNotNull())
                        .and(SysMenuTableDef.SYS_MENU.PERMS.ne(""))
                        .and(SysMenuTableDef.SYS_MENU.MENU_ID.in(QueryWrapper.create()
                                .select(roleMenu.MENU_ID)
                                .from(roleMenu)
                                .where(roleMenu.ROLE_ID.eq(roleId)))));
        return collectPerms(menus);
    }

    @Override
    public List<SysMenu> selectMenuTreeByUserId(Long userId) {
        List<SysMenu> menus;
        if (SecurityUtils.isAdmin(userId)) {
            menus = menuMapper.selectListByQuery(baseTreeQuery());
        } else {
            QueryWrapper query = baseTreeQuery();
            query.and(userMenuCondition(userId));
            menus = menuMapper.selectListByQuery(query);
        }
        return buildTree(fillMissingAncestors(menus));
    }

    @Override
    public List<SysMenu> selectMenuTreeAll() {
        return buildTree(menuMapper.selectListByQuery(baseTreeQuery()));
    }

    @Override
    public List<SysMenu> selectMenuTree(SysMenu menu, Long userId) {
        // 含目录/菜单/按钮全部类型，按 parentId 组装为树；selectMenuList 返回的是本次查询新建的对象，无跨请求 mutation
        return buildTree(selectMenuList(menu, userId));
    }

    @Override
    public List<Long> selectMenuListByRoleId(Long roleId) {
        List<SysRoleMenu> list = roleMenuMapper.selectListByQuery(
                QueryWrapper.create().where(SysRoleMenuTableDef.SYS_ROLE_MENU.ROLE_ID.eq(roleId)));
        return list.stream().map(SysRoleMenu::getMenuId).toList();
    }

    @Override
    public SysMenu selectMenuById(Long menuId) {
        return menuMapper.selectOneById(menuId);
    }

    @Override
    public boolean hasChildByMenuId(Long menuId) {
        return menuMapper.selectCountByQuery(
                QueryWrapper.create().where(SysMenuTableDef.SYS_MENU.PARENT_ID.eq(menuId))) > 0;
    }

    @Override
    public boolean insertMenu(SysMenu menu) {
        if (!checkMenuNameUnique(menu)) {
            throw new ServiceException("新增菜单'" + menu.getMenuName() + "'失败，菜单名称已存在");
        }
        AuditUtils.fillCreate(menu);
        return menuMapper.insertSelective(menu) > 0;
    }

    @Override
    public boolean updateMenu(SysMenu menu) {
        if (!checkMenuNameUnique(menu)) {
            throw new ServiceException("修改菜单'" + menu.getMenuName() + "'失败，菜单名称已存在");
        }
        if (menu.getMenuId().equals(menu.getParentId())) {
            throw new ServiceException("修改菜单'" + menu.getMenuName() + "'失败，上级菜单不能选择自己");
        }
        AuditUtils.fillUpdate(menu);
        return menuMapper.update(menu, true) > 0;
    }

    @Override
    public boolean deleteMenuById(Long menuId) {
        if (hasChildByMenuId(menuId)) {
            throw new ServiceException("存在子菜单，不允许删除");
        }
        long assigned = roleMenuMapper.selectCountByQuery(
                QueryWrapper.create().where(SysRoleMenuTableDef.SYS_ROLE_MENU.MENU_ID.eq(menuId)));
        if (assigned > 0) {
            throw new ServiceException("菜单已分配给角色，不允许删除");
        }
        return menuMapper.deleteById(menuId) > 0;
    }

    @Override
    public boolean checkMenuNameUnique(SysMenu menu) {
        SysMenuTableDef table = SysMenuTableDef.SYS_MENU;
        QueryWrapper query = QueryWrapper.create()
                .where(table.MENU_NAME.eq(menu.getMenuName()))
                .and(table.PARENT_ID.eq(menu.getParentId()));
        if (menu.getMenuId() != null) {
            query.and(table.MENU_ID.ne(menu.getMenuId()));
        }
        return menuMapper.selectCountByQuery(query) == 0;
    }

    /** 用户可见菜单：menu_id 属于该用户所有角色分配的菜单 */
    private QueryCondition userMenuCondition(Long userId) {
        SysRoleMenuTableDef roleMenu = SysRoleMenuTableDef.SYS_ROLE_MENU;
        SysUserRoleTableDef userRole = SysUserRoleTableDef.SYS_USER_ROLE;
        return SysMenuTableDef.SYS_MENU.MENU_ID.in(QueryWrapper.create()
                .select(roleMenu.MENU_ID)
                .from(roleMenu)
                .where(roleMenu.ROLE_ID.in(QueryWrapper.create()
                        .select(userRole.ROLE_ID)
                        .from(userRole)
                        .where(userRole.USER_ID.eq(userId)))));
    }

    /**
     * 补齐已授权菜单缺失的祖先目录。
     *
     * 角色可以只勾选子菜单（父目录未勾或半选未入库），此时 TreeUtils 会将子菜单当作孤儿节点提升为根，
     * 而其 parentId 仍指向未授权的父菜单；前端据此生成的顶层路由 path 缺少前导 '/'，
     * router.addRoute 会直接抛错，登录守卫把它当失败处理后回滚会话，表现为“登录成功却进不了系统”。
     * 这里按 parentId 向上补查未授权的目录，恢复真实层级（如 /system/user）。
     * 仅影响路由树结构，不改变权限标识集合（那由 selectMenuPermsByUserId 独立查询）。
     */
    private List<SysMenu> fillMissingAncestors(List<SysMenu> menus) {
        if (menus.isEmpty()) {
            return menus;
        }
        SysMenuTableDef table = SysMenuTableDef.SYS_MENU;
        Map<Long, SysMenu> index = new LinkedHashMap<>();
        for (SysMenu menu : menus) {
            if (menu.getMenuId() != null) {
                index.put(menu.getMenuId(), menu);
            }
        }
        Set<Long> pending = new HashSet<>();
        for (SysMenu menu : menus) {
            Long parentId = menu.getParentId();
            if (parentId != null && parentId != 0L && !index.containsKey(parentId)) {
                pending.add(parentId);
            }
        }
        while (!pending.isEmpty()) {
            List<Long> ids = new ArrayList<>(pending);
            // 先清空再补查：已入树的节点不重复触发，父级数据成环时也能自然收敛
            pending.clear();
            List<SysMenu> ancestors = menuMapper.selectListByQuery(QueryWrapper.create()
                    .where(table.MENU_ID.in(ids))
                    .and(table.MENU_TYPE.eq("M"))
                    .and(table.STATUS.eq("0")));
            for (SysMenu ancestor : ancestors) {
                if (ancestor.getMenuId() == null || index.containsKey(ancestor.getMenuId())) {
                    continue;
                }
                index.put(ancestor.getMenuId(), ancestor);
                Long parentId = ancestor.getParentId();
                if (parentId != null && parentId != 0L && !index.containsKey(parentId)) {
                    pending.add(parentId);
                }
            }
        }
        List<SysMenu> filled = new ArrayList<>(index.values());
        // 与 baseTreeQuery 的排序保持一致，避免补入的目录打乱菜单展示顺序
        filled.sort((a, b) -> {
            long parentA = a.getParentId() == null ? 0L : a.getParentId();
            long parentB = b.getParentId() == null ? 0L : b.getParentId();
            if (parentA != parentB) {
                return Long.compare(parentA, parentB);
            }
            int orderA = a.getOrderNum() == null ? 0 : a.getOrderNum();
            int orderB = b.getOrderNum() == null ? 0 : b.getOrderNum();
            return Integer.compare(orderA, orderB);
        });
        return filled;
    }

    /** 路由树基础查询：目录 + 菜单、正常状态 */
    private QueryWrapper baseTreeQuery() {
        SysMenuTableDef table = SysMenuTableDef.SYS_MENU;
        return QueryWrapper.create()
                .where(table.MENU_TYPE.in("M", "C"))
                .and(table.STATUS.eq("0"))
                .orderBy(table.PARENT_ID, true)
                .orderBy(table.ORDER_NUM, true);
    }

    private List<SysMenu> buildTree(List<SysMenu> menus) {
        return TreeUtils.build(menus, SysMenu::getMenuId, SysMenu::getParentId, SysMenu::getChildren, 0L);
    }

    private Set<String> collectPerms(List<SysMenu> menus) {
        Set<String> perms = new HashSet<>();
        for (SysMenu menu : menus) {
            String perm = menu.getPerms();
            if (StringUtils.isBlank(perm)) {
                continue;
            }
            for (String one : perm.split(",")) {
                if (StringUtils.isNotBlank(one)) {
                    perms.add(one.trim());
                }
            }
        }
        return perms;
    }

    private QueryWrapper buildQuery(SysMenu menu) {
        SysMenuTableDef table = SysMenuTableDef.SYS_MENU;
        return QueryWrapper.create()
                .where(table.MENU_NAME.like(menu.getMenuName()).when(StringUtils.isNotBlank(menu.getMenuName())))
                .and(table.STATUS.eq(menu.getStatus()).when(StringUtils.isNotBlank(menu.getStatus())))
                .and(table.VISIBLE.eq(menu.getVisible()).when(StringUtils.isNotBlank(menu.getVisible())));
    }
}