package com.expensetracker.budget;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    /** "left join fetch": budgets without a category (overall budgets) must be included too. */
    @Query("select b from Budget b left join fetch b.category where b.user.id = :userId order by b.name")
    List<Budget> findAllForUser(@Param("userId") Long userId);

    @Query("select b from Budget b left join fetch b.category where b.user.id = :userId and b.active = true")
    List<Budget> findActiveForUser(@Param("userId") Long userId);

    @Query("select b from Budget b left join fetch b.category where b.id = :id and b.user.id = :userId")
    Optional<Budget> findOwned(@Param("id") Long id, @Param("userId") Long userId);

    long countByCategoryId(Long categoryId);
}
