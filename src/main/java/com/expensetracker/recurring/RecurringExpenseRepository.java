package com.expensetracker.recurring;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface RecurringExpenseRepository extends JpaRepository<RecurringExpense, Long> {

    @Query("select r from RecurringExpense r join fetch r.category where r.user.id = :userId order by r.nextRunDate, r.id")
    List<RecurringExpense> findAllForUser(@Param("userId") Long userId);

    @Query("select r from RecurringExpense r join fetch r.category join fetch r.user where r.id = :id and r.user.id = :userId")
    Optional<RecurringExpense> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    @Query("select r from RecurringExpense r join fetch r.category join fetch r.user where r.id = :id")
    Optional<RecurringExpense> findWithDetails(@Param("id") Long id);

    /** Only ids: each item is then processed in its own transaction. */
    @Query("select r.id from RecurringExpense r where r.active = true and r.nextRunDate <= :today order by r.id")
    List<Long> findDueIds(@Param("today") LocalDate today);

    long countByCategoryId(Long categoryId);

    long countByActiveTrue();
}
