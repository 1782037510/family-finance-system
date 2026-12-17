package com.finance.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 分类支出统计
 */
@Data
public class CategoryStatVO {

    private String name;

    private BigDecimal amount;
}
