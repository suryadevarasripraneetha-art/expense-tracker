package com.expensetracker.expense;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import com.expensetracker.common.DailyTotal;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * JpaSpecificationExecutor adds findAll(Specification, Pageable): queries built
 * at runtime from whichever filters the user sent.
 */
public interface ExpenseRepository extends JpaRepository<Expense, Long>, JpaSpecificationExecutor<Expense> {

    /**
     * @EntityGraph loads each expense's category in the SAME query (a JOIN).
     * Without it, showing 20 expenses with their category names would run
     * 1 query for the list + 20 more for the categories: the "N+1 problem".
     */
    @Override
    @EntityGraph(attributePaths = "category")
    Page<Expense> findAll(Specification<Expense> spec, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    long countByCategoryId(Long categoryId);

    /** Total spent in a date range. coalesce: SUM over zero rows is NULL in SQL, we want 0. */
    @Query("""
            select coalesce(sum(e.amount), 0) from Expense e
             where e.user.id = :userId and e.spentOn between :from and :to
            """)
    BigDecimal sumBetween(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select coalesce(sum(e.amount), 0) from Expense e
             where e.user.id = :userId and e.category.id = :categoryId and e.spentOn between :from and :to
            """)
    BigDecimal sumInCategoryBetween(@Param("userId") Long userId, @Param("categoryId") Long categoryId,
                                    @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** All users together (admin statistics). */
    @Query("select coalesce(sum(e.amount), 0) from Expense e where e.spentOn between :from and :to")
    BigDecimal sumAllBetween(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select count(e) from Expense e where e.user.id = :userId and e.spentOn between :from and :to")
    long countBetween(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    /** Totals per day; the database does the adding up, Java only receives one row per day. */
    @Query("""
            select new com.expensetracker.common.DailyTotal(e.spentOn, sum(e.amount))
              from Expense e
             where e.user.id = :userId and e.spentOn between :from and :to
             group by e.spentOn
             order by e.spentOn
            """)
    List<DailyTotal> dailyTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select new com.expensetracker.expense.CategoryTotal(c.id, c.name, c.color, sum(e.amount), count(e))
              from Expense e join e.category c
             where e.user.id = :userId and e.spentOn between :from and :to
             group by c.id, c.name, c.color
             order by sum(e.amount) desc
            """)
    List<CategoryTotal> categoryTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
