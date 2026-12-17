package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账单新增入参
 */
@Data
@Schema(description = "账单新增入参")
public class BillCreateDTO implements Serializable {

    @Schema(description = "账套ID", example = "1")
    @NotNull(message = "账套不能为空")
    private Long bookId;

    @Schema(description = "收支分类ID", example = "2")
    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @Schema(description = "金额", example = "88.50")
    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于 0")
    private BigDecimal amount;

    @Schema(description = "类型 1收入 2支出", example = "2")
    @NotNull(message = "收支类型不能为空")
    @Min(value = 1, message = "类型只能是 1 或 2")
    @Max(value = 2, message = "类型只能是 1 或 2")
    private Integer type;

    @Schema(description = "支付方式", example = "微信")
    private String payType;

    @Schema(description = "备注", example = "午餐")
    @Size(max = 200, message = "备注最多 200 字")
    private String remark;

    @Schema(description = "收支发生时间")
    @NotNull(message = "收支时间不能为空")
    private LocalDateTime billTime;
}
