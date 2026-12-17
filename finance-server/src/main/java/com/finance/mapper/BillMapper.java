package com.finance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.finance.dto.BillQueryDTO;
import com.finance.entity.Bill;
import com.finance.vo.BillVO;
import com.finance.vo.CategoryStatVO;
import com.finance.vo.CategoryUsedVO;
import com.finance.vo.TrendPointVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BillMapper extends BaseMapper<Bill> {

    /**
     * 账单联表分页查询（含账套名、分类名、录入人）
     * 复杂联表 SQL 写在 XML：resources/mybatis/mapper/BillMapper.xml
     */
    IPage<BillVO> selectBillPage(Page<BillVO> page,
                                 @Param("q") BillQueryDTO query,
                                 @Param("scopeUserId") Long scopeUserId);

    /**
     * 统计某账套、某分类、某个月份的支出总额（预算校验用）
     * <p>
     * 末尾的 FOR UPDATE 是关键：MySQL 默认 REPEATABLE READ，事务里第一条普通 SELECT
     * 就把快照定死了；报销审核这类「一个事务里先查单据、再查预算、再插账单」的流程，
     * 即使预算锁串行化了两个请求，后一个请求用的仍是自己开头那份旧快照，
     * 照样能通过预算校验（实测 500 预算放进了 1200.06 的三笔）。
     * 加 FOR UPDATE 变成当前读，读的是已提交的最新数据。
     * 调用方本来就持有「账套+分类+月份」的 Redis 锁，锁窗口很短，不会造成长时间行锁等待。
     */
    @Select("""
            SELECT IFNULL(SUM(amount), 0)
            FROM t_bill
            WHERE book_id = #{bookId}
              AND category_id = #{categoryId}
              AND type = 2
              AND deleted = 0
              AND bill_time >= #{start}
              AND bill_time < #{end}
            FOR UPDATE
            """)
    BigDecimal sumMonthlyExpense(@Param("bookId") Long bookId,
                                 @Param("categoryId") Long categoryId,
                                 @Param("start") LocalDateTime start,
                                 @Param("end") LocalDateTime end);

    /**
     * 按类型统计某月金额；scopeUserId 非空时只统计本人数据
     */
    @Select("""
            SELECT IFNULL(SUM(amount), 0)
            FROM t_bill
            WHERE book_id = #{bookId}
              AND type = #{type}
              AND deleted = 0
              AND bill_time >= #{start}
              AND bill_time < #{end}
              AND (#{scopeUserId} IS NULL OR user_id = #{scopeUserId})
            """)
    BigDecimal sumByType(@Param("bookId") Long bookId,
                         @Param("type") Integer type,
                         @Param("start") LocalDateTime start,
                         @Param("end") LocalDateTime end,
                         @Param("scopeUserId") Long scopeUserId);

    /**
     * 支出按分类分组统计
     */
    @Select("""
            SELECT c.category_name AS name, IFNULL(SUM(b.amount), 0) AS amount
            FROM t_bill b
            INNER JOIN t_category c ON b.category_id = c.id
            WHERE b.book_id = #{bookId}
              AND b.type = 2
              AND b.deleted = 0
              AND b.bill_time >= #{start}
              AND b.bill_time < #{end}
              AND (#{scopeUserId} IS NULL OR b.user_id = #{scopeUserId})
            GROUP BY c.category_name
            ORDER BY amount DESC
            """)
    List<CategoryStatVO> sumExpenseByCategory(@Param("bookId") Long bookId,
                                              @Param("start") LocalDateTime start,
                                              @Param("end") LocalDateTime end,
                                              @Param("scopeUserId") Long scopeUserId);

    /**
     * 按分类汇总本月支出（分类预算使用率页面用，需要 categoryId 而不只是名称）
     */
    @Select("""
            SELECT category_id AS categoryId, IFNULL(SUM(amount), 0) AS amount
            FROM t_bill
            WHERE book_id = #{bookId}
              AND type = 2
              AND deleted = 0
              AND bill_time >= #{start}
              AND bill_time < #{end}
            GROUP BY category_id
            """)
    List<CategoryUsedVO> sumExpensePerCategory(@Param("bookId") Long bookId,
                                              @Param("start") LocalDateTime start,
                                              @Param("end") LocalDateTime end);

    /**
     * 月度收支趋势（报表折线图用），按月份分组
     */
    @Select("""
            SELECT DATE_FORMAT(bill_time, '%Y-%m') AS month,
                   IFNULL(SUM(CASE WHEN type = 1 THEN amount ELSE 0 END), 0) AS income,
                   IFNULL(SUM(CASE WHEN type = 2 THEN amount ELSE 0 END), 0) AS expense
            FROM t_bill
            WHERE book_id = #{bookId}
              AND deleted = 0
              AND bill_time >= #{start}
              AND bill_time < #{end}
              AND (#{scopeUserId} IS NULL OR user_id = #{scopeUserId})
            GROUP BY DATE_FORMAT(bill_time, '%Y-%m')
            ORDER BY month
            """)
    List<TrendPointVO> sumMonthlyTrend(@Param("bookId") Long bookId,
                                       @Param("start") LocalDateTime start,
                                       @Param("end") LocalDateTime end,
                                       @Param("scopeUserId") Long scopeUserId);

    /**
     * 统计某分类下的有效账单数量（删除分类前校验）
     */
    @Select("SELECT COUNT(1) FROM t_bill WHERE category_id = #{categoryId} AND deleted = 0")
    Long countByCategoryId(@Param("categoryId") Long categoryId);
}
