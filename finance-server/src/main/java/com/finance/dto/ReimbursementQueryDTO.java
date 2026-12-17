package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 报销单分页查询入参
 */
@Data
@Schema(description = "报销单分页查询入参")
public class ReimbursementQueryDTO implements Serializable {

    @Schema(description = "账套ID")
    private Long bookId;

    @Schema(description = "状态 0待审核 1通过 2驳回")
    private Integer status;

    @Schema(description = "页码，从 1 开始")
    private Long pageNum = 1L;

    @Schema(description = "每页条数")
    private Long pageSize = 10L;
}
