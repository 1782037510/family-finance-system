package com.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.finance.dto.ReimbursementQueryDTO;
import com.finance.entity.Reimbursement;
import com.finance.vo.ReimbursementVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface ReimbursementMapper extends BaseMapper<Reimbursement> {

    /**
     * 报销单联表分页查询（含账套名、分类名、申请人、审核人）
     * scopeUserId 非空时只返回本人提交的单据（数据权限 dataScope=1）
     */
    @Select("""
            SELECT r.id,
                   r.reimb_no    AS reimbNo,
                   r.book_id     AS bookId,
                   b.book_name   AS bookName,
                   r.category_id AS categoryId,
                   c.category_name AS categoryName,
                   r.amount,
                   r.reason,
                   r.status,
                   r.reject_msg  AS rejectMsg,
                   r.user_id     AS userId,
                   u.nickname    AS userName,
                   r.audit_user  AS auditUser,
                   au.nickname   AS auditUserName,
                   r.audit_time  AS auditTime,
                   r.create_time AS createTime
            FROM t_reimbursement r
            LEFT JOIN t_account_book b ON r.book_id = b.id
            LEFT JOIN t_category c ON r.category_id = c.id
            LEFT JOIN t_user u ON r.user_id = u.id
            LEFT JOIN t_user au ON r.audit_user = au.id
            WHERE r.deleted = 0
              AND (#{q.bookId} IS NULL OR r.book_id = #{q.bookId})
              AND (#{q.status} IS NULL OR r.status = #{q.status})
              AND (#{scopeUserId} IS NULL OR r.user_id = #{scopeUserId})
            ORDER BY r.id DESC
            """)
    IPage<ReimbursementVO> selectReimbPage(Page<ReimbursementVO> page,
                                          @Param("q") ReimbursementQueryDTO query,
                                          @Param("scopeUserId") Long scopeUserId);

    /**
     * 审核状态机条件更新：仅当单据处于「待审核」时才允许更新。
     * 返回受影响行数，0 表示状态已被他人变更，本次审核失败。
     */
    @Update("""
            UPDATE t_reimbursement
            SET status = #{newStatus},
                audit_user = #{auditUser},
                audit_time = NOW(),
                reject_msg = #{rejectMsg},
                version = version + 1
            WHERE id = #{id}
              AND status = 0
              AND deleted = 0
            """)
    int auditWithStatusCheck(@Param("id") Long id,
                             @Param("newStatus") Integer newStatus,
                             @Param("auditUser") Long auditUser,
                             @Param("rejectMsg") String rejectMsg);

    /**
     * 撤销：条件更新保证只有在「待审核」状态下才能撤销，返回 0 表示状态已变更。
     * <p>
     * 撤销后状态置为 3「已撤销」，不再只打删除标记——单据仍在列表里可查，
     * 状态能一眼看出是被申请人自己撤回的，财务对账不会对不上。
     */
    @Update("""
            UPDATE t_reimbursement
            SET status = 3,
                version = version + 1
            WHERE id = #{id}
              AND status = 0
              AND deleted = 0
            """)
    int cancelIfPending(@Param("id") Long id);
}
