package com.finance.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.finance.common.aop.OperateLogContext;
import com.finance.common.exception.BusinessException;
import com.finance.common.result.ResultCode;
import com.finance.common.util.BigDecimalUtil;
import com.finance.common.util.NoUtil;
import com.finance.dto.BillCreateDTO;
import com.finance.dto.ReimbursementAuditDTO;
import com.finance.dto.ReimbursementCreateDTO;
import com.finance.dto.ReimbursementQueryDTO;
import com.finance.entity.AccountBook;
import com.finance.entity.Category;
import com.finance.entity.Reimbursement;
import com.finance.entity.Role;
import com.finance.entity.User;
import com.finance.mapper.AccountBookMapper;
import com.finance.mapper.CategoryMapper;
import com.finance.mapper.ReimbursementMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.UserMapper;
import com.finance.service.BillService;
import com.finance.service.ReimbursementService;
import com.finance.vo.ReimbursementVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 报销服务实现
 * <p>
 * 企业级要点：
 * 1. 提交幂等：同一人、同账套、同分类、同金额不允许存在两张待审核单据；
 * 2. 审核状态机：条件更新（WHERE status = 0），并发审核只有一次成功，其余返回「状态已变更」；
 * 3. 审核通过与生成账单在同一事务：预算不足则整体回滚，不会出现「审核通过但账单没生成」；
 * 4. 账单写入 reimb_id，数据库唯一索引保证同一报销单只能生成一笔账单；
 * 5. 撤销同样使用条件更新，已审核单据无法撤销。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReimbursementServiceImpl implements ReimbursementService {

    private static final int STATUS_PENDING = 0;

    private static final int STATUS_PASSED = 1;

    private static final int STATUS_REJECTED = 2;

    private static final int STATUS_CANCELLED = 3;

    private static final int TYPE_EXPENSE = 2;

    private final ReimbursementMapper reimbursementMapper;

    private final CategoryMapper categoryMapper;

    private final AccountBookMapper accountBookMapper;

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    private final BillService billService;

    private final NoUtil noUtil;

    @Override
    public ReimbursementVO create(ReimbursementCreateDTO dto) {
        AccountBook book = accountBookMapper.selectById(dto.getBookId());
        if (book == null || (book.getStatus() != null && book.getStatus() == 0)) {
            throw new BusinessException(ResultCode.BOOK_DISABLED);
        }

        Category category = categoryMapper.selectById(dto.getCategoryId());
        if (category == null || !category.getBookId().equals(dto.getBookId())) {
            throw new BusinessException("分类不存在，或不属于所选账套");
        }
        if (!category.getType().equals(TYPE_EXPENSE)) {
            throw new BusinessException("报销只能选择支出类分类");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        BigDecimal amount = BigDecimalUtil.scale2(dto.getAmount());

        // 幂等校验：同一人同分类同金额的待审核单据只允许存在一张
        Long pending = reimbursementMapper.selectCount(new LambdaQueryWrapper<Reimbursement>()
                .eq(Reimbursement::getUserId, userId)
                .eq(Reimbursement::getBookId, dto.getBookId())
                .eq(Reimbursement::getCategoryId, dto.getCategoryId())
                .eq(Reimbursement::getAmount, amount)
                .eq(Reimbursement::getStatus, STATUS_PENDING));
        if (pending != null && pending > 0) {
            throw new BusinessException(ResultCode.REPEAT_SUBMIT.getCode(),
                    "你已提交过相同的待审核报销单，请等待审核完成");
        }

        Reimbursement reimb = new Reimbursement();
        reimb.setReimbNo(noUtil.reimbNo());
        reimb.setBookId(dto.getBookId());
        reimb.setCategoryId(dto.getCategoryId());
        reimb.setAmount(amount);
        reimb.setReason(dto.getReason().trim());
        reimb.setStatus(STATUS_PENDING);
        reimb.setUserId(userId);
        reimb.setVersion(0);
        try {
            reimbursementMapper.insert(reimb);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 数据库唯一索引 uk_reimb_pending 兜底：并发下同时提交两张相同待审核单据
            throw new BusinessException(ResultCode.REPEAT_SUBMIT.getCode(),
                    "你已提交过相同的待审核报销单，请等待审核完成");
        }

        log.info("报销单提交成功: reimbNo={}, amount={}, userId={}", reimb.getReimbNo(), amount, userId);
        return toVO(reimb, book.getBookName(), category.getCategoryName());
    }

    @Override
    public IPage<ReimbursementVO> page(ReimbursementQueryDTO dto) {
        long pageNum = dto.getPageNum() == null || dto.getPageNum() < 1 ? 1L : dto.getPageNum();
        long pageSize = dto.getPageSize() == null || dto.getPageSize() < 1 ? 10L
                : Math.min(dto.getPageSize(), 100L);

        Page<ReimbursementVO> page = new Page<>(pageNum, pageSize);
        Long scopeUserId = currentDataScope() == 1 ? StpUtil.getLoginIdAsLong() : null;
        IPage<ReimbursementVO> result = reimbursementMapper.selectReimbPage(page, dto, scopeUserId);
        result.getRecords().forEach(vo -> vo.setStatusName(statusName(vo.getStatus())));
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void audit(Long id, ReimbursementAuditDTO dto) {
        Reimbursement reimb = reimbursementMapper.selectById(id);
        if (reimb == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "报销单不存在");
        }
        if (reimb.getStatus() == null || reimb.getStatus() != STATUS_PENDING) {
            throw new BusinessException(ResultCode.REIMB_NOT_PENDING);
        }

        boolean pass = Boolean.TRUE.equals(dto.getPass());
        if (!pass && (dto.getRejectMsg() == null || dto.getRejectMsg().isBlank())) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "驳回时必须填写驳回意见");
        }

        Long auditorId = StpUtil.getLoginIdAsLong();
        // 自审拦截：审核人不能是申请人本人，避免自己给自己批钱
        if (reimb.getUserId() != null && reimb.getUserId().equals(auditorId)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(),
                    "不能审核自己提交的报销单，请由他人审核");
        }
        int newStatus = pass ? STATUS_PASSED : STATUS_REJECTED;

        // 审核前的单据状态作为「修改前」快照
        OperateLogContext.setBefore(reimb);

        // 状态机条件更新：并发下只有一个审核请求能命中 status = 0
        int affected = reimbursementMapper.auditWithStatusCheck(
                id, newStatus, auditorId, pass ? null : dto.getRejectMsg().trim());
        if (affected == 0) {
            throw new BusinessException(ResultCode.REIMB_STATUS_CHANGED);
        }

        if (pass) {
            // 审核通过：以申请人名义生成账单，占预算；失败则整体回滚审核状态
            BillCreateDTO billDTO = new BillCreateDTO();
            billDTO.setBookId(reimb.getBookId());
            billDTO.setCategoryId(reimb.getCategoryId());
            billDTO.setAmount(reimb.getAmount());
            billDTO.setType(TYPE_EXPENSE);
            billDTO.setPayType("报销");
            billDTO.setRemark("报销通过：" + reimb.getReason());
            billDTO.setBillTime(LocalDateTime.now());
            billService.createWithOwner(billDTO, reimb.getUserId(), reimb.getId());
            log.info("报销审核通过并生成账单: reimbNo={}", reimb.getReimbNo());
        } else {
            log.info("报销审核驳回: reimbNo={}", reimb.getReimbNo());
        }
    }

    @Override
    public void cancel(Long id) {
        Reimbursement reimb = reimbursementMapper.selectById(id);
        if (reimb == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "报销单不存在");
        }
        Long userId = StpUtil.getLoginIdAsLong();
        // 撤销是「申请人撤回自己的单子」，任何数据范围都只允许本人操作；
        // 管理员要撤别人已提交的单子应走驳回，而不是撤销。
        if (reimb.getUserId() == null || !reimb.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能撤销自己提交的报销单");
        }
        OperateLogContext.setBefore(reimb);

        int affected = reimbursementMapper.cancelIfPending(id);
        if (affected == 0) {
            throw new BusinessException(ResultCode.REIMB_NOT_PENDING);
        }
    }

    private Integer currentDataScope() {
        User user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null || user.getRoleId() == null) {
            return 1;
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return role == null || role.getDataScope() == null ? 1 : role.getDataScope();
    }

    private String statusName(Integer status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case STATUS_PENDING -> "待审核";
            case STATUS_PASSED -> "已通过";
            case STATUS_REJECTED -> "已驳回";
            case STATUS_CANCELLED -> "已撤销";
            default -> "未知";
        };
    }

    private ReimbursementVO toVO(Reimbursement reimb, String bookName, String categoryName) {
        ReimbursementVO vo = new ReimbursementVO();
        vo.setId(reimb.getId());
        vo.setReimbNo(reimb.getReimbNo());
        vo.setBookId(reimb.getBookId());
        vo.setBookName(bookName);
        vo.setCategoryId(reimb.getCategoryId());
        vo.setCategoryName(categoryName);
        vo.setAmount(reimb.getAmount());
        vo.setReason(reimb.getReason());
        vo.setStatus(reimb.getStatus());
        vo.setStatusName(statusName(reimb.getStatus()));
        vo.setUserId(reimb.getUserId());
        User applicant = userMapper.selectById(reimb.getUserId());
        vo.setUserName(applicant == null ? "" : applicant.getNickname());
        vo.setCreateTime(reimb.getCreateTime());
        return vo;
    }
}
