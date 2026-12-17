package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 月度趋势数据点（报表折线图用）
 */
@Data
@Schema(description = "月度趋势数据点")
public class TrendPointVO implements Serializable {

    @Schema(description = "月份 yyyy-MM")
    private String month;

    @Schema(description = "当月收入")
    private BigDecimal income;

    @Schema(description = "当月支出")
    private BigDecimal expense;

    @Schema(description = "当月结余 = 收入 - 支出")
    private BigDecimal balance;
}
