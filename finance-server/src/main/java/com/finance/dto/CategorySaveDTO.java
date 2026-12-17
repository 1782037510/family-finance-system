package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 分类新增 / 修改入参
 */
@Data
@Schema(description = "分类新增或修改入参")
public class CategorySaveDTO implements Serializable {

    @Schema(description = "所属账套ID", example = "1")
    @NotNull(message = "账套不能为空")
    private Long bookId;

    @Schema(description = "分类名称", example = "餐饮")
    @NotBlank(message = "分类名称不能为空")
    @Size(max = 30, message = "分类名称最多 30 字")
    private String categoryName;

    @Schema(description = "类型 1收入 2支出", example = "2")
    @NotNull(message = "收支类型不能为空")
    @Min(value = 1, message = "类型只能是 1 或 2")
    @Max(value = 2, message = "类型只能是 1 或 2")
    private Integer type;

    @Schema(description = "月度预算额度，0 表示不限制", example = "1500.00")
    @DecimalMin(value = "0", message = "预算不能为负数")
    private BigDecimal budgetAmount;
}
