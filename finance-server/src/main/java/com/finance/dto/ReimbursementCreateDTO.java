package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 报销单提交入参
 */
@Data
@Schema(description = "报销单提交入参")
public class ReimbursementCreateDTO implements Serializable {

    @Schema(description = "账套ID", example = "1")
    @NotNull(message = "账套不能为空")
    private Long bookId;

    @Schema(description = "费用分类ID", example = "4")
    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @Schema(description = "报销金额", example = "120.00")
    @NotNull(message = "金额不能为空")
    @DecimalMin(value = "0.01", message = "金额必须大于 0")
    private BigDecimal amount;

    @Schema(description = "报销事由", example = "打车去客户现场")
    @NotBlank(message = "报销事由不能为空")
    @Size(max = 200, message = "报销事由最多 200 字")
    private String reason;
}
