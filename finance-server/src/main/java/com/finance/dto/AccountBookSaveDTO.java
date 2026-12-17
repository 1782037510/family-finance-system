package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 账套新增 / 修改入参
 */
@Data
@Schema(description = "账套新增或修改入参")
public class AccountBookSaveDTO implements Serializable {

    @Schema(description = "账套名称", example = "家庭账本")
    @NotBlank(message = "账套名称不能为空")
    @Size(max = 50, message = "账套名称最多 50 字")
    private String bookName;

    @Schema(description = "备注", example = "默认家庭收支账套")
    @Size(max = 200, message = "备注最多 200 字")
    private String remark;

    @Schema(description = "状态 1启用 0停用", example = "1")
    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态只能是 0 或 1")
    @Max(value = 1, message = "状态只能是 0 或 1")
    private Integer status;
}
