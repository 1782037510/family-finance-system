package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报销单展示对象
 */
@Data
@Schema(description = "报销单展示对象")
public class ReimbursementVO implements Serializable {

    private Long id;

    @Schema(description = "报销流水号")
    private String reimbNo;

    private Long bookId;

    private String bookName;

    private Long categoryId;

    private String categoryName;

    @Schema(description = "报销金额")
    private BigDecimal amount;

    @Schema(description = "报销事由")
    private String reason;

    @Schema(description = "状态 0待审核 1通过 2驳回")
    private Integer status;

    @Schema(description = "状态名称")
    private String statusName;

    @Schema(description = "驳回意见")
    private String rejectMsg;

    private Long userId;

    @Schema(description = "申请人")
    private String userName;

    private Long auditUser;

    @Schema(description = "审核人")
    private String auditUserName;

    private LocalDateTime auditTime;

    private LocalDateTime createTime;
}
