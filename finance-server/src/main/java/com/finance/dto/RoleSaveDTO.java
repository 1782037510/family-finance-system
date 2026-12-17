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
 * 角色新增 / 修改入参
 */
@Data
@Schema(description = "角色新增或修改入参")
public class RoleSaveDTO implements Serializable {

    @Schema(description = "角色名称", example = "财务管理员")
    @NotBlank(message = "角色名称不能为空")
    @Size(max = 30, message = "角色名称最多 30 字")
    private String roleName;

    @Schema(description = "角色标识，小写字母", example = "finance")
    @NotBlank(message = "角色标识不能为空")
    @Pattern(regexp = "^[a-z][a-z0-9_]{1,20}$", message = "角色标识需以小写字母开头，仅含小写字母、数字、下划线")
    private String roleKey;

    @Schema(description = "数据权限 1仅本人 3全部账套（2 为历史值，提交后按 3 处理）", example = "3")
    @NotNull(message = "数据权限不能为空")
    @Min(value = 1, message = "数据权限取值为 1 或 3")
    @Max(value = 3, message = "数据权限取值为 1 或 3")
    private Integer dataScope;
}
