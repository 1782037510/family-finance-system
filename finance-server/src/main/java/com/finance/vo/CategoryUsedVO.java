package com.finance.vo;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 按分类汇总的已用金额（内部统计用）
 */
@Data
public class CategoryUsedVO implements Serializable {

    private Long categoryId;

    private BigDecimal amount;
}
