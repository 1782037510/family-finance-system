package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 账单分页查询入参
 */
@Data
@Schema(description = "账单分页查询入参")
public class BillQueryDTO implements Serializable {

    @Schema(description = "账套ID")
    private Long bookId;

    @Schema(description = "分类ID")
    private Long categoryId;

    @Schema(description = "类型 1收入 2支出")
    private Integer type;

    @Schema(description = "开始时间")
    private LocalDateTime startTime;

    @Schema(description = "结束时间")
    private LocalDateTime endTime;

    @Schema(description = "页码，从 1 开始")
    private Long pageNum = 1L;

    @Schema(description = "每页条数")
    private Long pageSize = 10L;
}
