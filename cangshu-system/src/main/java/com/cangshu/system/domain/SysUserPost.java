package com.cangshu.system.domain;

import com.mybatisflex.annotation.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户与岗位关联 sys_user_post（联合主键，不做单主键映射）。
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(value = "sys_user_post", mapperGenerateEnable = false)
public class SysUserPost implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long userId;

    private Long postId;
}