package com.finance.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.finance.common.annotation.OperationLog;
import com.finance.common.result.R;
import com.finance.dto.AccountBookSaveDTO;
import com.finance.entity.AccountBook;
import com.finance.service.AccountBookService;
import io.swagger.v3.oas.annotations.Operation;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 账套接口
 */
@Tag(name = "账套管理")
@RestController
@RequestMapping("/api/book")
@RequiredArgsConstructor
public class AccountBookController {

    private final AccountBookService accountBookService;

    @Operation(summary = "查询启用账套列表（业务页面下拉用）")
    @GetMapping("/list")
    public R<List<AccountBook>> list() {
        return R.ok(accountBookService.listEnabled());
    }

    @Operation(summary = "查询全部账套（含停用，账套管理页用）")
    @SaCheckPermission("menu:book")
    @GetMapping("/all")
    public R<List<AccountBook>> all() {
        return R.ok(accountBookService.listAll());
    }

    @Operation(summary = "新增账套")
    @SaCheckPermission("book:add")
    @OperationLog(businessType = "账套", operateType = "新增")
    @PostMapping
    public R<Long> add(@Valid @RequestBody AccountBookSaveDTO dto) {
        return R.ok("账套新增成功", accountBookService.add(dto));
    }

    @Operation(summary = "修改账套（名称 / 备注 / 启用状态）")
    @SaCheckPermission("book:edit")
    @OperationLog(businessType = "账套", operateType = "修改")
    @PutMapping("/{id}")
    public R<Void> update(@PathVariable Long id, @Valid @RequestBody AccountBookSaveDTO dto) {
        accountBookService.update(id, dto);
        return R.ok();
    }

    @Operation(summary = "删除账套（存在账单或分类时拒绝）")
    @SaCheckPermission("book:edit")
    @OperationLog(businessType = "账套", operateType = "删除")
    @DeleteMapping("/{id}")
    public R<Void> delete(@PathVariable Long id) {
        accountBookService.delete(id);
        return R.ok();
    }
}
