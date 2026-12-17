package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 分类预算使用情况（分类预算页面用）
 */
@Data
@Schema(description = "分类预算使用情况")
public class CategoryBudgetVO implements Serializable {

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "类型 1收入 2支出")
    private Integer type;

    @Schema(description = "月度预算额度，0 表示未设置")
    private BigDecimal budgetAmount;

    @Schema(description = "本月已用金额")
    private BigDecimal usedAmount;

    @Schema(description = "本月剩余额度（未设置预算时为 null）")
    private BigDecimal remainAmount;

    @Schema(description = "使用率百分比，未设置预算时为 null")
    private Integer usagePercent;

    @Schema(description = "是否已超预算")
    private Boolean exceeded;
}
