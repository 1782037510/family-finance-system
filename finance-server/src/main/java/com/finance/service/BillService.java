package com.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.dto.BillCreateDTO;
import com.finance.dto.BillQueryDTO;
import com.finance.vo.BillExportVO;
import com.finance.vo.BillSummaryVO;
import com.finance.vo.BillVO;

import java.util.List;

/**
 * 账单服务
 */
public interface BillService {

    /**
     * 新增账单：预算校验 + 并发锁 + 流水号 + 数据权限
     */
    BillVO create(BillCreateDTO dto);

    /**
     * 以指定录入人身份新增账单，并写入报销单关联。
     * <p>
     * 报销审核通过后自动生成账单时使用：账单应记在申请人名下，而不是审核人名下；
     * reimbId 写入 t_bill.reimb_id，由数据库唯一索引 uk_bill_reimb_id 保证同一报销单只生成一笔账单。
     */
    BillVO createWithOwner(BillCreateDTO dto, Long ownerUserId, Long reimbId);

    /**
     * 分页查询：按账套 / 分类 / 时间筛选，按数据权限过滤
     */
    IPage<BillVO> page(BillQueryDTO dto);

    /**
     * 作废账单（逻辑删除）
     */
    void delete(Long id);

    /**
     * 修改账单：分类 / 金额 / 支付方式 / 备注 / 时间，重新做预算校验
     */
    BillVO update(Long id, BillCreateDTO dto);

    /**
     * 导出数据：与分页查询同样受数据权限约束，最多 5000 条
     */
    List<BillExportVO> exportData(BillQueryDTO dto);

    /**
     * 月度收支汇总（看板）：收入、支出、结余、分类支出占比
     */
    BillSummaryVO summary(Long bookId, String month);
}
