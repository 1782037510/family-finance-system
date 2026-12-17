package com.finance.service;

import com.finance.dto.AccountBookSaveDTO;
import com.finance.entity.AccountBook;

import java.util.List;

/**
 * 账套服务
 */
public interface AccountBookService {

    /**
     * 查询启用的账套列表（业务页面下拉用）
     */
    List<AccountBook> listEnabled();

    /**
     * 查询全部账套（含停用，账套管理页用）
     */
    List<AccountBook> listAll();

    /**
     * 新增账套，返回主键
     */
    Long add(AccountBookSaveDTO dto);

    /**
     * 修改账套
     */
    void update(Long id, AccountBookSaveDTO dto);

    /**
     * 删除账套，存在账单或分类引用时拒绝
     */
    void delete(Long id);
}
