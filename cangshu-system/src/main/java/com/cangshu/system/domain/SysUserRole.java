package com.cangshu.system.domain;

import com.mybatisflex.annotation.Table;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户与角色关联 sys_user_role（联合主键，不做单主键映射）。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "用户角色关联")
@Table(value = "sys_user_role", mapperGenerateEnable = false)
public class SysUserRole implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "角色ID")
    private Long roleId;

    public SysUserRole(Long userId) {
        this.userId = userId;
    }
}