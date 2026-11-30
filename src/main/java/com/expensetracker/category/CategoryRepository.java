package com.expensetracker.category;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Defaults + this user's own categories ("visible" to the user). */
    @Query("select c from Category c where c.user is null or c.user.id = :userId order by lower(c.name)")
    List<Category> findVisible(@Param("userId") Long userId);

    @Query("select c from Category c where c.id = :id and (c.user is null or c.user.id = :userId)")
    Optional<Category> findVisibleById(@Param("id") Long id, @Param("userId") Long userId);

    @Query("""
            select count(c) > 0 from Category c
             where lower(c.name) = lower(:name) and (c.user is null or c.user.id = :userId)
            """)
    boolean existsVisibleByName(@Param("name") String name, @Param("userId") Long userId);

    @Query("""
            select count(c) > 0 from Category c
             where lower(c.name) = lower(:name) and (c.user is null or c.user.id = :userId) and c.id <> :excludeId
            """)
    boolean existsVisibleByNameExcluding(@Param("name") String name, @Param("userId") Long userId,
                                         @Param("excludeId") Long excludeId);
}
