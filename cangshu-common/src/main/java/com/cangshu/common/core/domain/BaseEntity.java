package com.cangshu.common.core.domain;

import com.mybatisflex.annotation.Column;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 实体基类：审计字段直接参与 SQL，其余为透传字段（不映射数据库列）。
 */
@Getter
@Setter
public class BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 创建者 */
    @Schema(description = "创建者")
    private String createBy;

    /** 创建时间 */
    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    /** 更新者 */
    @Schema(description = "更新者")
    private String updateBy;

    /** 更新时间 */
    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    /** 备注 */
    @Schema(description = "备注")
    private String remark;

    /** 搜索值（非数据库字段） */
    @Schema(description = "搜索值（非数据库字段）")
    @Column(ignore = true)
    private String searchValue;

    /** 请求参数（非数据库字段） */
    @Schema(hidden = true)
    @Column(ignore = true)
    private Map<String, Object> params;

    /** 数据权限-部门范围（非数据库字段，由 DataScopeAspect 填充） */
    @Schema(hidden = true)
    @Column(ignore = true)
    private List<Long> dataScopeDeptIds;

    /** 数据权限-仅本人可见（非数据库字段，由 DataScopeAspect 填充） */
    @Schema(hidden = true)
    @Column(ignore = true)
    private boolean selfScope;

    public Map<String, Object> getParams() {
        if (params == null) {
            params = new HashMap<>();
        }
        return params;
    }
}