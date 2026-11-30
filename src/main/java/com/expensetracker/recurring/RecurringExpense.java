package com.expensetracker.recurring;

import com.expensetracker.category.Category;
import com.expensetracker.common.entity.BaseEntity;
import com.expensetracker.expense.PaymentMethod;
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

/** A template for an expense that repeats; the daily job creates the actual expenses. */
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "recurring_expenses")
public class RecurringExpense extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 255)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", length = 20)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Frequency frequency;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "occurrences_generated", nullable = false)
    private int occurrencesGenerated;

    @Column(name = "next_run_date", nullable = false)
    private LocalDate nextRunDate;

    @Column(nullable = false)
    private boolean active = true;

    public RecurringExpense(User user) {
        this.user = user;
    }

    /**
     * (Re)starts the schedule at the first occurrence on or after {@code today}.
     * Past occurrences are NOT created automatically: add those as normal expenses.
     */
    public void scheduleFrom(LocalDate today) {
        occurrencesGenerated = frequency.firstIndexOnOrAfter(startDate, today);
        nextRunDate = frequency.occurrence(startDate, occurrencesGenerated);
    }

    public boolean isFinishedAt(LocalDate date) {
        return endDate != null && date.isAfter(endDate);
    }

    /** Marks the current occurrence as created and moves to the next one. */
    public void advance() {
        occurrencesGenerated++;
        nextRunDate = frequency.occurrence(startDate, occurrencesGenerated);
        if (isFinishedAt(nextRunDate)) {
            active = false;
        }
    }
}
