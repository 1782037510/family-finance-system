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
 * 报销单实体，对应 t_reimbursement
 */
@Data
@TableName("t_reimbursement")
public class Reimbursement implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String reimbNo;

    private Long bookId;

    private Long categoryId;

    private BigDecimal amount;

    private String reason;

    /** 0 待审核，1 通过，2 驳回 */
    private Integer status;

    private String rejectMsg;

    private Long userId;

    private Long auditUser;

    private LocalDateTime auditTime;

    /** 乐观锁版本号，Redis 不可用时降级使用 */
    private Integer version;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer deleted;
}
