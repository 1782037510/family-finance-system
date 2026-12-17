package com.finance.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serializable;

/**
 * 报销单审核入参
 */
@Data
@Schema(description = "报销单审核入参")
public class ReimbursementAuditDTO implements Serializable {

    @Schema(description = "是否通过：true 通过，false 驳回", example = "true")
    @NotNull(message = "审核结果不能为空")
    private Boolean pass;

    @Schema(description = "驳回意见，驳回时必填", example = "缺少发票")
    @Size(max = 200, message = "驳回意见最多 200 字")
    private String rejectMsg;
}
