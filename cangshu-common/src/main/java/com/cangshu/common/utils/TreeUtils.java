package com.cangshu.common.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * 通用树构建工具（O(n)）：菜单、部门等结构化数据统一走这里。
 *
 * @param <T> 节点类型
 * @param <K> 主键类型
 */
public final class TreeUtils {

    private TreeUtils() {
    }

    /**
     * 构建树。
     *
     * @param nodes        节点集合（要求节点自身可携带 children，如 SysMenu.getChildren）
     * @param idGetter     主键提取
     * @param parentGetter 父键提取
     * @param childrenGetter 子节点集合提取（需返回可变集合）
     * @param rootParentId 根节点的父键标识（如 0L 或 null 表示父键缺失即为根）
     */
    public static <T, K> List<T> build(List<T> nodes,
                                       Function<T, K> idGetter,
                                       Function<T, K> parentGetter,
                                       Function<T, List<T>> childrenGetter,
                                       K rootParentId) {
        if (nodes == null || nodes.isEmpty()) {
            return new ArrayList<>();
        }
        Map<K, T> index = new LinkedHashMap<>();
        for (T node : nodes) {
            K id = idGetter.apply(node);
            if (id != null) {
                index.put(id, node);
            }
        }
        List<T> roots = new ArrayList<>();
        for (T node : nodes) {
            K parentId = parentGetter.apply(node);
            boolean isRoot = parentId == null
                    || Objects.equals(parentId, rootParentId)
                    || !index.containsKey(parentId)
                    || Objects.equals(parentId, idGetter.apply(node));
            if (isRoot) {
                roots.add(node);
            } else {
                List<T> children = childrenGetter.apply(index.get(parentId));
                if (children != null) {
                    children.add(node);
                }
            }
        }
        return roots;
    }
}