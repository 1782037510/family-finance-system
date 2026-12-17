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
import com.finance.common.util.RedisLockUtil;
import com.finance.dto.BillCreateDTO;
import com.finance.dto.BillQueryDTO;
import com.finance.entity.AccountBook;
import com.finance.entity.Bill;
import com.finance.entity.Category;
import com.finance.entity.Role;
import com.finance.entity.User;
import com.finance.mapper.AccountBookMapper;
import com.finance.mapper.BillMapper;
import com.finance.mapper.CategoryMapper;
import com.finance.mapper.RoleMapper;
import com.finance.mapper.UserMapper;
import com.finance.service.BillService;
import com.finance.vo.BillExportVO;
import com.finance.vo.BillSummaryVO;
import com.finance.vo.BillVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * 账单服务实现
 * <p>
 * 企业级要点：
 * 1. 支出按「账套 + 分类 + 月份」加分布式锁，防止并发突破预算；
 * 2. 预算为 0 视为未设置，不做拦截；
 * 3. 金额全部 BigDecimal 计算；
 * 4. 单据号由后端 Redis 序列生成，数据库唯一索引兜底；
 * 5. 数据权限：仅本人可见的数据，查询时强制 user_id 过滤。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BillServiceImpl implements BillService {

    private static final int TYPE_INCOME = 1;

    private static final int TYPE_EXPENSE = 2;

    /** 单次导出上限，超过直接提示缩小范围 */
    private static final int EXPORT_MAX = 5000;

    private final BillMapper billMapper;

    private final CategoryMapper categoryMapper;

    private final AccountBookMapper accountBookMapper;

    private final UserMapper userMapper;

    private final RoleMapper roleMapper;

    private final NoUtil noUtil;

    private final RedisLockUtil lockUtil;

    @Override
    public BillVO create(BillCreateDTO dto) {
        return doCreate(dto, StpUtil.getLoginIdAsLong(), null);
    }

    @Override
    public BillVO createWithOwner(BillCreateDTO dto, Long ownerUserId, Long reimbId) {
        return doCreate(dto, ownerUserId, reimbId);
    }

    /**
     * 记账核心逻辑：校验账套与分类、预算锁校验、生成单据号、落库。
     *
     * @param userId  账单归属人（报销通过时传申请人，日常记账传当前登录人）
     * @param reimbId 关联报销单ID，日常记账传 null
     */
    private BillVO doCreate(BillCreateDTO dto, Long userId, Long reimbId) {
        AccountBook book = accountBookMapper.selectById(dto.getBookId());
        if (book == null || (book.getStatus() != null && book.getStatus() == 0)) {
            throw new BusinessException(ResultCode.BOOK_DISABLED);
        }

        Category category = categoryMapper.selectById(dto.getCategoryId());
        if (category == null || !category.getBookId().equals(dto.getBookId())) {
            throw new BusinessException("分类不存在，或不属于所选账套");
        }
        if (!category.getType().equals(dto.getType())) {
            throw new BusinessException("分类类型与收支类型不一致");
        }

        BigDecimal amount = BigDecimalUtil.scale2(dto.getAmount());

        Bill bill = new Bill();
        bill.setBillNo(noUtil.billNo());
        bill.setBookId(dto.getBookId());
        bill.setCategoryId(dto.getCategoryId());
        bill.setReimbId(reimbId);
        bill.setAmount(amount);
        bill.setType(dto.getType());
        bill.setPayType(dto.getPayType());
        bill.setRemark(dto.getRemark());
        bill.setUserId(userId);
        bill.setBillTime(dto.getBillTime());

        if (dto.getType() == TYPE_EXPENSE) {
            // 预算校验和落库必须在同一把锁内，否则「查已用」和「插新单」之间会被并发插入，
            // 两个请求都读到旧值，双双通过校验，最终突破预算。
            YearMonth yearMonth = YearMonth.from(dto.getBillTime());
            List<String> held = acquireBudgetLocks(
                    List.of(budgetLockKey(dto.getBookId(), dto.getCategoryId(), yearMonth)));
            try {
                checkBudget(dto.getBookId(), dto.getCategoryId(), yearMonth, category, amount, null);
                insertBill(bill);
                // 外层可能还有事务（报销审核），锁要等提交后再还，否则提交前会被下一个请求读到旧值
                releaseAfterTransaction(held);
            } catch (RuntimeException e) {
                releaseLocks(held);
                throw e;
            }
        } else {
            insertBill(bill);
        }

        log.info("账单新增成功: billNo={}, amount={}, userId={}", bill.getBillNo(), amount, userId);
        User operator = userMapper.selectById(userId);
        return toVO(bill, book.getBookName(), category.getCategoryName(),
                operator == null ? "" : operator.getNickname());
    }

    /**
     * 落库：唯一索引兜底，单据号重复或同一报销单重复生成账单时转成业务提示
     */
    private void insertBill(Bill bill) {
        try {
            billMapper.insert(bill);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ResultCode.BILL_NO_DUPLICATE.getCode(),
                    "单据重复提交或已生成账单，请勿重复操作");
        }
    }

    /** 账单旧值快照：applyUpdate 会就地改实体，直接存对象会把「修改前」也改掉 */
    private java.util.Map<String, Object> billSnapshot(Bill b) {
        java.util.LinkedHashMap<String, Object> m = new java.util.LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("billNo", b.getBillNo());
        m.put("bookId", b.getBookId());
        m.put("categoryId", b.getCategoryId());
        m.put("amount", b.getAmount());
        m.put("type", b.getType());
        m.put("payType", b.getPayType());
        m.put("remark", b.getRemark());
        m.put("billTime", b.getBillTime() == null ? null
                : b.getBillTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        m.put("userId", b.getUserId());
        return m;
    }

    /** 「账套 + 分类 + 月份」是预算的一个格子，锁按格子粒度 */
    private String budgetLockKey(Long bookId, Long categoryId, YearMonth yearMonth) {
        return "lock:budget:" + bookId + ":" + categoryId + ":" + yearMonth;
    }

    /**
     * 按 key 排序后依次加锁：两个请求锁同一批格子时顺序一致，不会互相等待成死锁
     */
    private List<String> acquireBudgetLocks(java.util.Collection<String> keys) {
        List<String> ordered = new ArrayList<>(new LinkedHashSet<>(keys));
        ordered.sort(String::compareTo);
        List<String> held = new ArrayList<>();
        for (String key : ordered) {
            if (!lockUtil.tryLock(key, 3, 15)) {
                releaseLocks(held);
                throw new BusinessException(ResultCode.LOCK_FAIL);
            }
            held.add(key);
        }
        return held;
    }

    private void releaseLocks(List<String> keys) {
        for (int i = keys.size() - 1; i >= 0; i--) {
            lockUtil.unlock(keys.get(i));
        }
    }

    /**
     * 锁的归还时机：有外层事务时挂到事务完成回调，提交后才释放；
     * 单独调用（无事务）时立即释放。
     * <p>
     * 报销审核通过会调用本类的 createWithOwner，此时 audit() 已开事务，
     * 如果仍在 finally 里解锁，锁会在事务提交前被还掉，下一个请求读到的还是旧数据。
     */
    private void releaseAfterTransaction(List<String> keys) {
        if (keys.isEmpty()) {
            return;
        }
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    releaseLocks(keys);
                }
            });
        } else {
            releaseLocks(keys);
        }
    }

    /**
     * 预算校验（调用方必须已持有该「账套+分类+月份」的锁）
     *
     * @param excludeBillId 修改账单时排除自身金额，避免把自己算两遍
     */
    private void checkBudget(Long bookId, Long categoryId, YearMonth yearMonth,
                             Category category, BigDecimal amount, Long excludeBillId) {
        BigDecimal budget = BigDecimalUtil.nullToZero(category.getBudgetAmount());
        // 预算为 0 视为未设置额度，不拦截
        if (!BigDecimalUtil.gt(budget, BigDecimal.ZERO)) {
            return;
        }
        LocalDateTime monthStart = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime monthEnd = yearMonth.plusMonths(1).atDay(1).atStartOfDay();
        BigDecimal used = billMapper.sumMonthlyExpense(bookId, categoryId, monthStart, monthEnd);

        if (excludeBillId != null) {
            Bill old = billMapper.selectById(excludeBillId);
            if (old != null && bookId.equals(old.getBookId()) && categoryId.equals(old.getCategoryId())
                    && old.getAmount() != null && old.getBillTime() != null
                    && YearMonth.from(old.getBillTime()).equals(yearMonth)) {
                used = BigDecimalUtil.subtract(used, old.getAmount());
            }
        }

        BigDecimal total = BigDecimalUtil.add(used, amount);
        if (BigDecimalUtil.gt(total, budget)) {
            throw new BusinessException(ResultCode.BUDGET_EXCEED.getCode(),
                    String.format("该分类本月预算 %s 元，已用 %s 元，本次 %s 元，超出预算",
                            budget.toPlainString(), used.toPlainString(), amount.toPlainString()));
        }
    }

    @Override
    public BillVO update(Long id, BillCreateDTO dto) {
        Bill old = billMapper.selectById(id);
        if (old == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "账单不存在或已作废");
        }
        Long userId = StpUtil.getLoginIdAsLong();
        if (currentDataScope() == 1 && !old.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能修改自己录入的账单");
        }
        if (old.getReimbId() != null) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "报销审核生成的账单不允许直接修改，请先处理对应报销单");
        }

        AccountBook book = accountBookMapper.selectById(dto.getBookId());
        if (book == null || (book.getStatus() != null && book.getStatus() == 0)) {
            throw new BusinessException(ResultCode.BOOK_DISABLED);
        }
        Category category = categoryMapper.selectById(dto.getCategoryId());
        if (category == null || !category.getBookId().equals(dto.getBookId())) {
            throw new BusinessException("分类不存在，或不属于所选账套");
        }
        if (!category.getType().equals(dto.getType())) {
            throw new BusinessException("分类类型与收支类型不一致");
        }

        BigDecimal amount = BigDecimalUtil.scale2(dto.getAmount());

        // 改动前的旧值留给审计切面，作为「修改前」快照
        OperateLogContext.setBefore(billSnapshot(old));

        if (dto.getType() == TYPE_EXPENSE) {
            YearMonth yearMonth = YearMonth.from(dto.getBillTime());
            // 改账套 / 分类 / 月份时，旧额度格子也要锁住，否则旧格子会被并发超支；
            // 两个 key 一起加锁并按字符串排序，避免两个改单请求交叉加锁死锁。
            List<String> keys = new ArrayList<>();
            keys.add(budgetLockKey(dto.getBookId(), dto.getCategoryId(), yearMonth));
            if (old.getType() != null && old.getType() == TYPE_EXPENSE && old.getBillTime() != null) {
                keys.add(budgetLockKey(old.getBookId(), old.getCategoryId(), YearMonth.from(old.getBillTime())));
            }
            List<String> held = acquireBudgetLocks(keys);
            try {
                checkBudget(dto.getBookId(), dto.getCategoryId(), yearMonth, category, amount, id);
                applyUpdate(old, dto, amount);
                releaseAfterTransaction(held);
            } catch (RuntimeException e) {
                releaseLocks(held);
                throw e;
            }
        } else {
            applyUpdate(old, dto, amount);
        }

        log.info("账单修改成功: billNo={}, amount={}, userId={}", old.getBillNo(), amount, userId);
        User owner = userMapper.selectById(old.getUserId());
        return toVO(old, book.getBookName(), category.getCategoryName(),
                owner == null ? "" : owner.getNickname());
    }

    private void applyUpdate(Bill bill, BillCreateDTO dto, BigDecimal amount) {
        bill.setBookId(dto.getBookId());
        bill.setCategoryId(dto.getCategoryId());
        bill.setAmount(amount);
        bill.setType(dto.getType());
        bill.setPayType(dto.getPayType());
        bill.setRemark(dto.getRemark());
        bill.setBillTime(dto.getBillTime());
        billMapper.updateById(bill);
    }

    @Override
    public IPage<BillVO> page(BillQueryDTO dto) {
        long pageNum = dto.getPageNum() == null || dto.getPageNum() < 1 ? 1L : dto.getPageNum();
        long pageSize = dto.getPageSize() == null || dto.getPageSize() < 1 ? 10L
                : Math.min(dto.getPageSize(), 100L);

        Page<BillVO> page = new Page<>(pageNum, pageSize);

        // 数据权限：范围=1（仅本人）时，强制只返回自己的单据
        Long scopeUserId = null;
        if (currentDataScope() == 1) {
            scopeUserId = StpUtil.getLoginIdAsLong();
        }
        return billMapper.selectBillPage(page, dto, scopeUserId);
    }

    @Override
    public void delete(Long id) {
        Bill bill = billMapper.selectById(id);
        if (bill == null) {
            throw new BusinessException(ResultCode.NOT_FOUND.getCode(), "账单不存在或已作废");
        }
        Long userId = StpUtil.getLoginIdAsLong();
        if (currentDataScope() == 1 && !bill.getUserId().equals(userId)) {
            throw new BusinessException(ResultCode.FORBIDDEN.getCode(), "只能作废自己录入的账单");
        }
        // 作废前把旧值留痕，「作废」日志才有据可查（原来是只记 id）
        OperateLogContext.setBefore(billSnapshot(bill));
        // 逻辑删除：deleted 置 1，财务数据不物理删除
        billMapper.deleteById(id);
    }

    @Override
    public BillSummaryVO summary(Long bookId, String month) {
        YearMonth yearMonth;
        try {
            yearMonth = (month == null || month.isBlank()) ? YearMonth.now() : YearMonth.parse(month);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(), "月份格式应为 yyyy-MM");
        }
        LocalDateTime start = yearMonth.atDay(1).atStartOfDay();
        LocalDateTime end = yearMonth.plusMonths(1).atDay(1).atStartOfDay();
        Long scopeUserId = currentDataScope() == 1 ? StpUtil.getLoginIdAsLong() : null;

        BigDecimal income = BigDecimalUtil.scale2(
                billMapper.sumByType(bookId, TYPE_INCOME, start, end, scopeUserId));
        BigDecimal expense = BigDecimalUtil.scale2(
                billMapper.sumByType(bookId, TYPE_EXPENSE, start, end, scopeUserId));

        BillSummaryVO vo = new BillSummaryVO();
        vo.setIncome(income);
        vo.setExpense(expense);
        vo.setBalance(BigDecimalUtil.subtract(income, expense));
        vo.setCategoryStats(billMapper.sumExpenseByCategory(bookId, start, end, scopeUserId));
        return vo;
    }

    @Override
    public List<BillExportVO> exportData(BillQueryDTO dto) {
        // 导出同样受数据权限约束
        Long scopeUserId = currentDataScope() == 1 ? StpUtil.getLoginIdAsLong() : null;
        // 多取一条用于判断是否超限，超限直接报错，绝不静默截断
        Page<BillVO> page = new Page<>(1, EXPORT_MAX + 1);
        IPage<BillVO> result = billMapper.selectBillPage(page, dto, scopeUserId);
        if (result.getRecords().size() > EXPORT_MAX) {
            throw new BusinessException(ResultCode.PARAM_ERROR.getCode(),
                    "本次导出超过 " + EXPORT_MAX + " 条，请缩小时间范围或按账套分批导出");
        }

        return result.getRecords().stream().map(vo -> {
            BillExportVO export = new BillExportVO();
            export.setBillNo(vo.getBillNo());
            export.setBookName(vo.getBookName());
            export.setCategoryName(vo.getCategoryName());
            export.setTypeName(vo.getType() != null && vo.getType() == TYPE_INCOME ? "收入" : "支出");
            export.setAmount(vo.getAmount());
            export.setPayType(vo.getPayType());
            export.setRemark(vo.getRemark());
            export.setUserName(vo.getUserName());
            export.setBillTime(vo.getBillTime() == null ? "" : vo.getBillTime().toString().replace('T', ' '));
            return export;
        }).toList();
    }

    /**
     * 当前用户数据权限范围：1 仅本人，2 本账套，3 全部账套
     */
    private Integer currentDataScope() {
        User user = userMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null || user.getRoleId() == null) {
            return 1;
        }
        Role role = roleMapper.selectById(user.getRoleId());
        return role == null || role.getDataScope() == null ? 1 : role.getDataScope();
    }

    private BillVO toVO(Bill bill, String bookName, String categoryName, String userName) {
        BillVO vo = new BillVO();
        vo.setId(bill.getId());
        vo.setBillNo(bill.getBillNo());
        vo.setBookId(bill.getBookId());
        vo.setBookName(bookName);
        vo.setCategoryId(bill.getCategoryId());
        vo.setCategoryName(categoryName);
        vo.setAmount(bill.getAmount());
        vo.setType(bill.getType());
        vo.setPayType(bill.getPayType());
        vo.setRemark(bill.getRemark());
        vo.setUserId(bill.getUserId());
        vo.setUserName(userName);
        vo.setBillTime(bill.getBillTime());
        vo.setCreateTime(bill.getCreateTime());
        return vo;
    }
}
