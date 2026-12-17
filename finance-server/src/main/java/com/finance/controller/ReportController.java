package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.finance.common.result.R;
import com.finance.service.BillService;
import com.finance.service.ReportService;
import com.finance.vo.BillSummaryVO;
import com.finance.vo.TrendPointVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 报表统计接口
 */
@Tag(name = "报表统计")
@RestController
@RequestMapping("/api/report")
@RequiredArgsConstructor
public class ReportController {

    private final ReportService reportService;

    private final BillService billService;

    @Operation(summary = "月度收支趋势（最近 N 个月）")
    @SaCheckPermission("menu:report")
    @GetMapping("/trend")
    public R<List<TrendPointVO>> trend(
            @Parameter(description = "账套ID") @RequestParam Long bookId,
            @Parameter(description = "统计月数，默认 6，最大 24") @RequestParam(required = false) Integer months) {
        return R.ok(reportService.monthlyTrend(bookId, months));
    }

    @Operation(summary = "某月分类支出排行与汇总（报表页复用看板口径）")
    @SaCheckPermission("menu:report")
    @GetMapping("/summary")
    public R<BillSummaryVO> summary(
            @Parameter(description = "账套ID") @RequestParam Long bookId,
            @Parameter(description = "月份 yyyy-MM，默认当月") @RequestParam(required = false) String month) {
        return R.ok(billService.summary(bookId, month));
    }
}
