package com.finance.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.finance.dto.ReimbursementAuditDTO;
import com.finance.dto.ReimbursementCreateDTO;
import com.finance.dto.ReimbursementQueryDTO;
import com.finance.vo.ReimbursementVO;

/**
 * 报销服务
 */
public interface ReimbursementService {

    /**
     * 提交报销单（幂等：同人同分类同金额不允许重复提交待审核单据）
     */
    ReimbursementVO create(ReimbursementCreateDTO dto);

    /**
     * 分页查询，按数据权限过滤
     */
    IPage<ReimbursementVO> page(ReimbursementQueryDTO dto);

    /**
     * 审核：通过时自动生成账单（占预算），驳回时记录意见。
     * 状态机条件更新 + 事务，保证并发审核只有一次生效。
     */
    void audit(Long id, ReimbursementAuditDTO dto);

    /**
     * 撤销：仅待审核状态可撤销
     */
    void cancel(Long id);
}
