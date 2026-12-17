package com.finance.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.common.util.BigDecimalUtil;
import com.finance.dto.CategorySaveDTO;
import com.finance.entity.AccountBook;
import com.finance.entity.Category;
import com.finance.entity.Reimbursement;
import com.finance.mapper.AccountBookMapper;
import com.finance.mapper.BillMapper;
import com.finance.mapper.CategoryMapper;
import com.finance.mapper.ReimbursementMapper;
import com.finance.service.CategoryService;
import com.finance.vo.CategoryBudgetVO;
import com.finance.vo.CategoryUsedVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 收支分类服务实现
 * <p>
 * 企业级要点：
 * 1. 预算使用率按「账套 + 分类 + 月份」聚合统计，一次 SQL 完成，不在循环里查库；
 * 2. 删除分类前校验引用（账单 / 报销单），避免产生孤儿数据；
 * 3. 同账套同类型下分类名称唯一，防止重复分类导致预算统计混乱。
 */
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

    private final CategoryMapper categoryMapper;

    private final BillMapper billMapper;

    private final AccountBookMapper accountBookMapper;

    private final ReimbursementMapper reimbursementMapper;

    @Override
    public List<Category> listByBook(Long bookId, Integer type) {
        return categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                .eq(Category::getBookId, bookId)
                .eq(type != null, Category::getType, type)
                .orderByAsc(Category::getType)
                .orderByAsc(Category::getId));
    }

    @Override
    public List<CategoryBudgetVO> budgetUsage(Long bookId, String month) {
        YearMonth yearMonth = parseMonth(month);
        LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime end = yearMonth.plusMonths(1).atDay(1).atStartOfDay();

        Map<Long, BigDecimal> usedMap = new HashMap<>();
        for (CategoryUsedVO used : billMapper.sumExpensePerCategory(bookId, start, end)) {
            usedMap.put(used.getCategoryId(), BigDecimalUtil.scale2(used.getAmount()));
        }

        return listByBook(bookId, null).stream().map(c -> {
            CategoryBudgetVO vo = new CategoryBudgetVO();
            vo.setCategoryId(c.getId());
            vo.setCategoryName(c.getCategoryName());
            vo.setType(c.getType());
            vo.setBudgetAmount(BigDecimalUtil.scale2(c.getBudgetAmount()));

            BigDecimal used = BigDecimalUtil.scale2(usedMap.get(c.getId()));
            vo.setUsedAmount(used);

            BigDecimal budget = BigDecimalUtil.nullToZero(c.getBudgetAmount());
            if (BigDecimalUtil.gt(budget, BigDecimal.ZERO)) {
                vo.setRemainAmount(BigDecimalUtil.subtract(budget, used));
                vo.setUsagePercent(used.multiply(BigDecimal.valueOf(100))
                        .divide(budget, 0, RoundingMode.HALF_UP).intValue());
                vo.setExceeded(BigDecimalUtil.gt(used, budget));
            } else {
                // 预算为 0 视为不限制
                vo.setRemainAmount(null);
                vo.setUsagePercent(null);
                vo.setExceeded(false);
            }
            return vo;
        }).toList();
    }

    @Override
    public Long add(CategorySaveDTO dto) {
        AccountBook book = accountBookMapper.selectById(dto.getBookId());
        if (book == null) {
            throw new BusinessException("账套不存在");
        }
        checkNameDuplicate(dto.getBookId(), dto.getType(), dto.getCategoryName(), null);

        Category category = new Category();
        category.setBookId(dto.getBookId());
        category.setCategoryName(dto.getCategoryName().trim());
        category.setType(dto.getType());
        category.setBudgetAmount(BigDecimalUtil.scale2(dto.getBudgetAmount()));
        categoryMapper.insert(category);
        return category.getId();
    }

    @Override
    public void update(Long id, CategorySaveDTO dto) {
        Category exist = categoryMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "分类不存在");
        }
        checkNameDuplicate(dto.getBookId(), dto.getType(), dto.getCategoryName(), id);

        Category category = new Category();
        category.setId(id);
        category.setBookId(dto.getBookId());
        category.setCategoryName(dto.getCategoryName().trim());
        category.setType(dto.getType());
        category.setBudgetAmount(BigDecimalUtil.scale2(dto.getBudgetAmount()));
        categoryMapper.updateById(category);
    }

    @Override
    public void delete(Long id) {
        Category exist = categoryMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "分类不存在");
        }
        Long billCount = billMapper.countByCategoryId(id);
        if (billCount != null && billCount > 0) {
            throw new BusinessException("该分类下还有 " + billCount + " 笔账单，不能删除");
        }
        Long reimbCount = reimbursementMapper.selectCount(new LambdaQueryWrapper<Reimbursement>()
                .eq(Reimbursement::getCategoryId, id));
        if (reimbCount != null && reimbCount > 0) {
            throw new BusinessException("该分类下还有报销单，不能删除");
        }
        categoryMapper.deleteById(id);
    }

    /**
     * 同账套同类型下分类名称不允许重复
     */
    private void checkNameDuplicate(Long bookId, Integer type, String name, Long excludeId) {
        Long count = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getBookId, bookId)
                .eq(Category::getType, type)
                .eq(Category::getCategoryName, name.trim())
                .ne(excludeId != null, Category::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException("同一账套下已存在同名分类：" + name);
        }
    }

    private YearMonth parseMonth(String month) {
        try {
            return (month == null || month.isBlank()) ? YearMonth.now() : YearMonth.parse(month);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "月份格式应为 yyyy-MM");
        }
    }
}
