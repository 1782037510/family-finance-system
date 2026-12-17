package com.finance.service;

import com.finance.dto.CategorySaveDTO;
import com.finance.entity.Category;
import com.finance.vo.CategoryBudgetVO;

import java.util.List;

/**
 * 收支分类服务
 */
public interface CategoryService {

    /**
     * 按账套查询分类，可按收支类型过滤（1 收入 / 2 支出）
     */
    List<Category> listByBook(Long bookId, Integer type);

    /**
     * 查询某账套下各分类的本月预算使用情况（预算、已用、剩余、使用率）
     */
    List<CategoryBudgetVO> budgetUsage(Long bookId, String month);

    /**
     * 新增分类，返回主键
     */
    Long add(CategorySaveDTO dto);

    /**
     * 修改分类（名称 / 预算额度）
     */
    void update(Long id, CategorySaveDTO dto);

    /**
     * 删除分类，存在账单引用时拒绝
     */
    void delete(Long id);
}
