package com.finance.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 月度收支汇总（看板用）
 */
@Data
public class BillSummaryVO {

    private BigDecimal income;

    private BigDecimal expense;

    private BigDecimal balance;

    private List<CategoryStatVO> categoryStats;
}
