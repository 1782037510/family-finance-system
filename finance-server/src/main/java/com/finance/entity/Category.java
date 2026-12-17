package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收支分类实体，对应 t_category
 */
@Data
@TableName("t_category")
public class Category implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long bookId;

    private String categoryName;

    /** 1 收入，2 支出 */
    private Integer type;

    /** 月度预算额度，禁止使用 double */
    private BigDecimal budgetAmount;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
