package com.expensetracker.income;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    /** Spring Data adds LIMIT/OFFSET and runs a matching COUNT query for the Page. */
    @Query("select i from Income i where i.user.id = :userId and i.receivedOn between :from and :to")
    Page<Income> findForUser(@Param("userId") Long userId, @Param("from") LocalDate from,
                             @Param("to") LocalDate to, Pageable pageable);

    /** Ownership check built into the query: someone else's id simply isn't found (404). */
    Optional<Income> findByIdAndUserId(Long id, Long userId);
}
