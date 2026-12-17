package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.finance.common.annotation.OperationLog;
import com.finance.common.result.R;
import com.finance.dto.CategorySaveDTO;
import com.finance.entity.Category;
import com.finance.service.CategoryService;
import com.finance.vo.CategoryBudgetVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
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

import java.util.List;

/**
 * 收支分类与预算接口
 */
@Tag(name = "分类预算")
@RestController
@RequestMapping("/api/category")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;

    @Operation(summary = "按账套查询分类（含预算额度）")
    // 记账 / 报销页面都要用它填分类下拉，只要有账套或账套查看权限就能读
    @SaCheckPermission(value = {"menu:bill", "menu:category"}, mode = cn.dev33.satoken.annotation.SaMode.OR)
    @GetMapping("/list")
    public R<List<Category>> list(
            @Parameter(description = "账套ID") @RequestParam Long bookId,
            @Parameter(description = "类型 1收入 2支出，不传查全部") @RequestParam(required = false) Integer type) {
        return R.ok(categoryService.listByBook(bookId, type));
    }

    @Operation(summary = "查询分类预算使用情况（预算、已用、剩余、使用率）")
    @SaCheckPermission("menu:category")
    @GetMapping("/budget-usage")
    public R<List<CategoryBudgetVO>> budgetUsage(
            @Parameter(description = "账套ID") @RequestParam Long bookId,
            @Parameter(description = "月份 yyyy-MM，默认当月") @RequestParam(required = false) String month) {
        return R.ok(categoryService.budgetUsage(bookId, month));
    }

    @Operation(summary = "新增分类")
    @SaCheckPermission("category:add")
    @OperationLog(businessType = "分类", operateType = "新增")
    @PostMapping
    public R<Long> add(@Valid @RequestBody CategorySaveDTO dto) {
        return R.ok("分类新增成功", categoryService.add(dto));
    }

    @Operation(summary = "修改分类（名称与预算额度）")
    @SaCheckPermission("category:edit")
    @OperationLog(businessType = "分类", operateType = "修改")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody CategorySaveDTO dto) {
        categoryService.update(id, dto);
        return R.ok();
    }

    @Operation(summary = "删除分类（存在账单或报销单时拒绝）")
    @SaCheckPermission("category:edit")
    @OperationLog(businessType = "分类", operateType = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        categoryService.delete(id);
        return R.ok();
    }
}
