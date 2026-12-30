package com.cangshu.common.core.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求体（JDK 25 record）。
 */
@Schema(description = "登录请求体")
public record LoginBody(
        @Schema(description = "用户名") @NotBlank(message = "用户名不能为空") String username,
        @Schema(description = "密码") @NotBlank(message = "密码不能为空") String password,
        @Schema(description = "验证码") String code,
        @Schema(description = "验证码唯一标识") String uuid) {
}