package com.expensetracker.savings;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {

    /** Derived query: Spring builds "where user.id = ? order by targetDate asc nulls ..., name asc" from the name. */
    List<SavingsGoal> findByUserIdOrderByTargetDateAscNameAsc(Long userId);

    Optional<SavingsGoal> findByIdAndUserId(Long id, Long userId);
}
