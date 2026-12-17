package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户新增 / 修改入参（系统管理-用户管理）
 */
@Data
@Schema(description = "用户新增或修改入参")
public class UserSaveDTO implements Serializable {

    @Schema(description = "登录账号，新增必填，修改时忽略", example = "zhangsan")
    @Pattern(regexp = "^[a-zA-Z0-9_]{3,20}$", message = "账号只能由 3-20 位字母、数字、下划线组成")
    private String username;

    @Schema(description = "昵称", example = "张三")
    @NotBlank(message = "昵称不能为空")
    @Size(max = 30, message = "昵称最多 30 字")
    private String nickname;

    @Schema(description = "角色ID", example = "3")
    @NotNull(message = "请选择角色")
    private Long roleId;

    @Schema(description = "状态 1启用 0禁用", example = "1")
    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态只能是 0 或 1")
    @Max(value = 1, message = "状态只能是 0 或 1")
    private Integer status;

    @Schema(description = "初始密码，不传默认 123456", example = "123456")
    @Size(min = 6, max = 20, message = "密码长度需为 6-20 位")
    private String password;
}
