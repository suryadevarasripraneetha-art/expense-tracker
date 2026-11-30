package com.expensetracker.budget;

import com.expensetracker.category.Category;
import com.expensetracker.common.DateRange;
import com.expensetracker.common.entity.BaseEntity;
import com.expensetracker.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A spending limit for a period, for one category or (category == null) for everything. */
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "budgets")
public class Budget extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private BudgetPeriod period;

    @Column(name = "start_date")
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "alert_threshold_percent", nullable = false)
    private int alertThresholdPercent = 80;

    @Column(nullable = false)
    private boolean active = true;

    public Budget(User user) {
        this.user = user;
    }

    /** The window this budget measures for a given day. */
    public DateRange rangeFor(LocalDate date) {
        return period.rangeFor(date, startDate, endDate);
    }

    /** Does an expense on this date (in this category) count towards this budget? */
    public boolean covers(LocalDate date, Long categoryId) {
        boolean categoryMatches = category == null || category.getId().equals(categoryId);
        return active && categoryMatches && rangeFor(date).contains(date);
    }
}
