package com.finance.service;

import com.finance.vo.TrendPointVO;

import java.util.List;

/**
 * 报表统计服务
 */
public interface ReportService {

    /**
     * 月度收支趋势：返回最近 N 个月（含当月），没有数据的月份补 0，保证折线图连续
     */
    List<TrendPointVO> monthlyTrend(Long bookId, Integer months);
}
