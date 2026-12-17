package com.finance.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账单视图对象
 */
@Data
@Schema(description = "账单视图对象")
public class BillVO implements Serializable {

    private Long id;

    @Schema(description = "单据流水号")
    private String billNo;

    private Long bookId;

    @Schema(description = "账套名称")
    private String bookName;

    private Long categoryId;

    @Schema(description = "分类名称")
    private String categoryName;

    @Schema(description = "金额")
    private BigDecimal amount;

    @Schema(description = "类型 1收入 2支出")
    private Integer type;

    private String payType;

    private String remark;

    private Long userId;

    @Schema(description = "录入人")
    private String userName;

    @Schema(description = "收支发生时间")
    private LocalDateTime billTime;

    private LocalDateTime createTime;
}
