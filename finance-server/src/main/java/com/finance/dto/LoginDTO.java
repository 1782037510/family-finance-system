package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.io.Serializable;

/**
 * 登录入参
 */
@Data
@Schema(description = "登录入参")
public class LoginDTO implements Serializable {

    @Schema(description = "登录账号", example = "admin")
    @NotBlank(message = "账号不能为空")
    private String username;

    @Schema(description = "登录密码", example = "123456")
    @NotBlank(message = "密码不能为空")
    private String password;
}
