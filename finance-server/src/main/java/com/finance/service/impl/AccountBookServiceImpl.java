package com.finance.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.dto.AccountBookSaveDTO;
import com.finance.entity.AccountBook;
import com.finance.entity.Bill;
import com.finance.entity.Category;
import com.finance.mapper.AccountBookMapper;
import com.finance.mapper.BillMapper;
import com.finance.mapper.CategoryMapper;
import com.finance.service.AccountBookService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 账套服务实现
 * <p>
 * 企业级要点：
 * 1. 账套名称唯一，避免下拉里出现两个同名账套导致记错账；
 * 2. 删除账套前校验引用（账单 / 分类），防止孤儿数据；
 * 3. 停用账套后记账接口会拦截（BillServiceImpl 校验 status）。
 */
@Service
@RequiredArgsConstructor
public class AccountBookServiceImpl implements AccountBookService {

    private final AccountBookMapper accountBookMapper;

    private final BillMapper billMapper;

    private final CategoryMapper categoryMapper;

    @Override
    public List<AccountBook> listEnabled() {
        return accountBookMapper.selectList(new LambdaQueryWrapper<AccountBook>()
                .eq(AccountBook::getStatus, 1)
                .orderByAsc(AccountBook::getId));
    }

    @Override
    public List<AccountBook> listAll() {
        return accountBookMapper.selectList(new LambdaQueryWrapper<AccountBook>()
                .orderByAsc(AccountBook::getId));
    }

    @Override
    public Long add(AccountBookSaveDTO dto) {
        checkNameDuplicate(dto.getBookName(), null);

        AccountBook book = new AccountBook();
        book.setBookName(dto.getBookName().trim());
        book.setRemark(dto.getRemark());
        book.setStatus(dto.getStatus());
        book.setCreateUser(StpUtil.getLoginIdAsLong());
        accountBookMapper.insert(book);
        return book.getId();
    }

    @Override
    public void update(Long id, AccountBookSaveDTO dto) {
        AccountBook exist = accountBookMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "账套不存在");
        }
        checkNameDuplicate(dto.getBookName(), id);

        AccountBook book = new AccountBook();
        book.setId(id);
        book.setBookName(dto.getBookName().trim());
        book.setRemark(dto.getRemark());
        book.setStatus(dto.getStatus());
        accountBookMapper.updateById(book);
    }

    @Override
    public void delete(Long id) {
        AccountBook exist = accountBookMapper.selectById(id);
        if (exist == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "账套不存在");
        }

        Long billCount = billMapper.selectCount(new LambdaQueryWrapper<Bill>()
                .eq(Bill::getBookId, id));
        if (billCount != null && billCount > 0) {
            throw new BusinessException("该账套下还有 " + billCount + " 笔账单，不能删除；可改为停用");
        }
        Long categoryCount = categoryMapper.selectCount(new LambdaQueryWrapper<Category>()
                .eq(Category::getBookId, id));
        if (categoryCount != null && categoryCount > 0) {
            throw new BusinessException("该账套下还有 " + categoryCount + " 个分类，不能删除；可改为停用");
        }
        accountBookMapper.deleteById(id);
    }

    private void checkNameDuplicate(String bookName, Long excludeId) {
        Long count = accountBookMapper.selectCount(new LambdaQueryWrapper<AccountBook>()
                .eq(AccountBook::getBookName, bookName.trim())
                .ne(excludeId != null, AccountBook::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException("账套名称已存在：" + bookName);
        }
    }
}
