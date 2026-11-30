package com.expensetracker.income;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.expensetracker.common.DailyTotal;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    /** Spring Data adds LIMIT/OFFSET and runs a matching COUNT query for the Page. */
    @Query("select i from Income i where i.user.id = :userId and i.receivedOn between :from and :to")
    Page<Income> findForUser(@Param("userId") Long userId, @Param("from") LocalDate from,
                             @Param("to") LocalDate to, Pageable pageable);

    /** Ownership check built into the query: someone else's id simply isn't found (404). */
    Optional<Income> findByIdAndUserId(Long id, Long userId);

    @Query("""
            select coalesce(sum(i.amount), 0) from Income i
             where i.user.id = :userId and i.receivedOn between :from and :to
            """)
    BigDecimal sumBetween(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select new com.expensetracker.common.DailyTotal(i.receivedOn, sum(i.amount))
              from Income i
             where i.user.id = :userId and i.receivedOn between :from and :to
             group by i.receivedOn
             order by i.receivedOn
            """)
    List<DailyTotal> dailyTotals(@Param("userId") Long userId, @Param("from") LocalDate from, @Param("to") LocalDate to);
}
