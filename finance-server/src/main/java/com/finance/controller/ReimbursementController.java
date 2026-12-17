package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.common.annotation.OperationLog;
import com.finance.common.result.R;
import com.finance.dto.ReimbursementAuditDTO;
import com.finance.dto.ReimbursementCreateDTO;
import com.finance.dto.ReimbursementQueryDTO;
import com.finance.service.ReimbursementService;
import com.finance.vo.ReimbursementVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 报销单据接口
 */
@Tag(name = "报销管理")
@RestController
@RequestMapping("/api/reimbursement")
@RequiredArgsConstructor
public class ReimbursementController {

    private final ReimbursementService reimbursementService;

    @Operation(summary = "提交报销单")
    @SaCheckPermission("reimbursement:add")
    @OperationLog(businessType = "报销", operateType = "提交")
    @PostMapping
    public R<ReimbursementVO> create(@Valid @RequestBody ReimbursementCreateDTO dto) {
        return R.ok("报销单提交成功", reimbursementService.create(dto));
    }

    @Operation(summary = "报销单分页查询")
    @SaCheckPermission("menu:reimbursement")
    @GetMapping("/page")
    public R<IPage<ReimbursementVO>> page(ReimbursementQueryDTO dto) {
        return R.ok(reimbursementService.page(dto));
    }

    @Operation(summary = "审核报销单（通过自动生成账单）")
    @SaCheckPermission("reimbursement:audit")
    @OperationLog(businessType = "报销", operateType = "审核")
    @PostMapping("/{id}/audit")
    public R<Void> audit(@PathVariable Long id, @Valid @RequestBody ReimbursementAuditDTO dto) {
        reimbursementService.audit(id, dto);
        return R.ok("审核完成", null);
    }

    @Operation(summary = "撤销报销单（仅待审核状态可撤销）")
    @SaCheckPermission("reimbursement:cancel")
    @OperationLog(businessType = "报销", operateType = "撤销")
    @DeleteMapping("/{id}")
    public R<Void> cancel(@PathVariable Long id) {
        reimbursementService.cancel(id);
        return R.ok("已撤销", null);
    }
}
