package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.alibaba.excel.EasyExcel;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.common.annotation.OperationLog;
import com.finance.common.result.R;
import com.finance.dto.BillCreateDTO;
import com.finance.dto.BillQueryDTO;
import com.finance.service.BillService;
import com.finance.vo.BillExportVO;
import com.finance.vo.BillSummaryVO;
import com.finance.vo.BillVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 收支账单接口
 */
@Tag(name = "收支账单")
@RestController
@RequestMapping("/api/bill")
@RequiredArgsConstructor
public class BillController {

    private final BillService billService;

    @Operation(summary = "新增账单（含预算校验）")
    @SaCheckPermission("bill:add")
    @OperationLog(businessType = "账单", operateType = "新增")
    @PostMapping
    public R<BillVO> create(@Valid @RequestBody BillCreateDTO dto) {
        return R.ok("记账成功", billService.create(dto));
    }

    @Operation(summary = "账单分页查询")
    @SaCheckPermission("menu:bill")
    @GetMapping("/page")
    public R<IPage<BillVO>> page(BillQueryDTO dto) {
        return R.ok(billService.page(dto));
    }

    @Operation(summary = "修改账单（重新校验预算）")
    @SaCheckPermission("bill:edit")
    @OperationLog(businessType = "账单", operateType = "修改")
    @PutMapping("/{id}")
    public R<BillVO> update(@PathVariable Long id, @Valid @RequestBody BillCreateDTO dto) {
        return R.ok("修改成功", billService.update(id, dto));
    }

    @Operation(summary = "作废账单")
    @SaCheckPermission("bill:delete")
    @OperationLog(businessType = "账单", operateType = "作废")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        billService.delete(id);
        return R.ok();
    }

    @Operation(summary = "月度收支汇总（看板用）")
    @SaCheckPermission("menu:bill")
    @GetMapping("/summary")
    public R<BillSummaryVO> summary(
            @RequestParam Long bookId,
            @RequestParam(required = false) String month) {
        return R.ok(billService.summary(bookId, month));
    }

    @Operation(summary = "导出账单 Excel")
    @SaCheckPermission("bill:export")
    @OperationLog(businessType = "账单", operateType = "导出")
    @GetMapping("/export")
    public void export(BillQueryDTO dto, HttpServletResponse response) throws IOException {
        List<BillExportVO> data = billService.exportData(dto);

        // 先在内存里生成完整工作簿，再一次性写给客户端：
        // 1) 生成阶段出错时响应还没提交，仍能返回 JSON 错误而不是 0 字节文件；
        // 2) 不受容器的输出流关闭时机影响。
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        EasyExcel.write(buffer, BillExportVO.class)
                .sheet("账单明细")
                .doWrite(data);
        byte[] bytes = buffer.toByteArray();

        // 财务数据不进浏览器缓存
        response.setHeader("Cache-Control", "no-store");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("账单明细.xlsx", StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
        // 让前端能读到文件名
        response.setHeader("Access-Control-Expose-Headers", "Content-Disposition");
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
        response.flushBuffer();
    }
}
