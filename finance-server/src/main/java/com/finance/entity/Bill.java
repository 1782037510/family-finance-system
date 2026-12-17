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
 * 收支账单实体，对应 t_bill
 */
@Data
@TableName("t_bill")
public class Bill implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String billNo;

    private Long bookId;

    private Long categoryId;

    /** 关联报销单 ID；唯一索引 uk_bill_reimb_id 防止同一报销重复生成账单 */
    private Long reimbId;

    /** 金额，必须 BigDecimal */
    private BigDecimal amount;

    /** 1 收入，2 支出 */
    private Integer type;

    private String payType;

    private String remark;

    private Long userId;

    private LocalDateTime billTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
