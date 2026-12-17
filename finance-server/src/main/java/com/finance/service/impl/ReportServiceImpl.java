package com.finance.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.common.util.BigDecimalUtil;
import com.finance.entity.Role;
import com.finance.entity.User;
import com.finance.mapper.BillMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.UserMapper;
import com.finance.service.ReportService;
import com.finance.vo.TrendPointVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 报表统计实现
 * <p>
 * 企业级要点：
 * 1. 一次分组 SQL 拿到全部月份数据，不在循环里查库；
 * 2. 缺失月份补 0，保证前端折线图不会断裂；
 * 3. 与账单查询一致地遵守数据权限（dataScope=1 只统计本人）。
 */
@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM");

    private static final int MAX_MONTHS = 24;

    private final BillMapper billMapper;

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    @Override
    public List<TrendPointVO> monthlyTrend(Long bookId, Integer months) {
        int count = (months == null || months < 1) ? 6 : Math.min(months, MAX_MONTHS);

        YearMonth current = YearMonth.now();
        YearMonth startMonth = current.minusMonths(count - 1L);
        LocalDateTime start = startMonth.atDay(1).atStartOfDay();
        LocalDateTime end = current.plusMonths(1).atDay(1).atStartOfDay();

        Long scopeUserId = currentDataScope() == 1 ? StpUtil.getLoginIdAsLong() : null;
        List<TrendPointVO> rows = billMapper.sumMonthlyTrend(bookId, start, end, scopeUserId);

        Map<String, TrendPointVO> rowMap = new HashMap<>();
        for (TrendPointVO row : rows) {
            rowMap.put(row.getMonth(), row);
        }

        List<TrendPointVO> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            YearMonth month = startMonth.plusMonths(i);
            String key = month.format(MONTH_FORMAT);
            TrendPointVO point = new TrendPointVO();
            point.setMonth(key);
            TrendPointVO exist = rowMap.get(key);
            point.setIncome(BigDecimalUtil.scale2(exist == null ? null : exist.getIncome()));
            point.setExpense(BigDecimalUtil.scale2(exist == null ? null : exist.getExpense()));
            point.setBalance(BigDecimalUtil.subtract(point.getIncome(), point.getExpense()));
            result.add(point);
        }
        return result;
    }

    private Integer currentDataScope() {
        User user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null || user.getRoleId() == null) {
            return 1;
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return role == null || role.getDataScope() == null ? 1 : role.getDataScope();
    }
}
