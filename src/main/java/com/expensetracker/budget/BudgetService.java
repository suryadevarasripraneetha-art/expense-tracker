package com.expensetracker.budget;

import com.expensetracker.budget.dto.BudgetAlert;
import com.expensetracker.budget.dto.BudgetRequest;
import com.expensetracker.budget.dto.BudgetResponse;
import com.expensetracker.budget.dto.BudgetStatus;
import com.expensetracker.category.CategoryService;
import com.expensetracker.common.DateRange;
import com.expensetracker.common.Money;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.expense.Expense;
import com.expensetracker.expense.ExpenseRepository;
import com.expensetracker.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final ExpenseRepository expenseRepository;
    private final CategoryService categoryService;
    private final UserRepository userRepository;
    private final Clock clock;

    public BudgetService(BudgetRepository budgetRepository, ExpenseRepository expenseRepository,
                         CategoryService categoryService, UserRepository userRepository, Clock clock) {
        this.budgetRepository = budgetRepository;
        this.expenseRepository = expenseRepository;
        this.categoryService = categoryService;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ CRUD

    @Transactional(readOnly = true)
    public List<BudgetResponse> list(Long userId) {
        return budgetRepository.findAllForUser(userId).stream().map(BudgetResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BudgetResponse get(Long userId, Long id) {
        return BudgetResponse.from(owned(userId, id));
    }

    @Transactional
    public BudgetResponse create(Long userId, BudgetRequest request) {
        Budget budget = new Budget(userRepository.getReferenceById(userId));
        apply(userId, budget, request);
        return BudgetResponse.from(budgetRepository.save(budget));
    }

    @Transactional
    public BudgetResponse update(Long userId, Long id, BudgetRequest request) {
        Budget budget = owned(userId, id);
        apply(userId, budget, request);
        return BudgetResponse.from(budget);
    }

    @Transactional
    public void delete(Long userId, Long id) {
        budgetRepository.delete(owned(userId, id));
    }

    // ------------------------------------------------------------------ status & alerts

    /** Every budget's progress in the window that contains {@code date} (default: today). */
    @Transactional(readOnly = true)
    public List<BudgetStatus> statuses(Long userId, LocalDate date) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        return budgetRepository.findAllForUser(userId).stream()
                .map(budget -> status(userId, budget, day))
                .toList();
    }

    /**
     * Called right after an expense is saved (same transaction, so the new expense
     * is included in the totals). Returns alerts only for budgets this expense
     * counts towards and that are now at WARNING or EXCEEDED.
     */
    @Transactional(readOnly = true)
    public List<BudgetAlert> alertsFor(Long userId, Expense expense) {
        return budgetRepository.findActiveForUser(userId).stream()
                .filter(budget -> budget.covers(expense.getSpentOn(), expense.getCategory().getId()))
                .map(budget -> status(userId, budget, expense.getSpentOn()))
                .filter(status -> status.level() != AlertLevel.OK)
                .map(BudgetService::toAlert)
                .toList();
    }

    private BudgetStatus status(Long userId, Budget budget, LocalDate day) {
        DateRange range = budget.rangeFor(day);
        BigDecimal spent = Money.of(budget.getCategory() == null
                ? expenseRepository.sumBetween(userId, range.from(), range.to())
                : expenseRepository.sumInCategoryBetween(userId, budget.getCategory().getId(), range.from(), range.to()));
        BigDecimal limit = budget.getAmount();
        BigDecimal percent = Money.percent(spent, limit);
        return new BudgetStatus(budget.getId(), budget.getName(),
                budget.getCategory() == null ? null : budget.getCategory().getId(),
                budget.getCategory() == null ? "All spending" : budget.getCategory().getName(),
                budget.getPeriod(), range.from(), range.to(), limit, spent, limit.subtract(spent), percent,
                levelFor(spent, limit, budget.getAlertThresholdPercent()));
    }

    /**
     * Compares exact money amounts, not the rounded percentage: 799.99 of 1000 is
     * 79.999%, which rounds to "80.0%" for display but must NOT trigger an 80% warning.
     */
    static AlertLevel levelFor(BigDecimal spent, BigDecimal limit, int thresholdPercent) {
        if (spent.compareTo(limit) > 0) {
            return AlertLevel.EXCEEDED; // "goes above the limit"
        }
        BigDecimal warnAt = limit.multiply(BigDecimal.valueOf(thresholdPercent)).divide(BigDecimal.valueOf(100));
        if (spent.compareTo(warnAt) >= 0) {
            return AlertLevel.WARNING;
        }
        return AlertLevel.OK;
    }

    private static BudgetAlert toAlert(BudgetStatus s) {
        String period = new DateRange(s.periodStart(), s.periodEnd()).label();
        String message = s.level() == AlertLevel.EXCEEDED
                ? "Expenditure exceeded! '%s' limit is %s for %s, and you've spent %s (%s%%)."
                        .formatted(s.name(), Money.format(s.limit()), period, Money.format(s.spent()), s.percentUsed())
                : "Heads up: '%s' is at %s%% - %s of %s spent (%s)."
                        .formatted(s.name(), s.percentUsed(), Money.format(s.spent()), Money.format(s.limit()), period);
        return new BudgetAlert(s.budgetId(), s.name(), s.level(), s.limit(), s.spent(), s.percentUsed(),
                s.periodStart(), s.periodEnd(), message);
    }

    // ------------------------------------------------------------------ helpers

    private void apply(Long userId, Budget budget, BudgetRequest request) {
        budget.setName(request.name().trim());
        budget.setAmount(Money.of(request.amount()));
        budget.setCategory(request.categoryId() == null ? null : categoryService.usableCategory(userId, request.categoryId()));
        budget.setPeriod(request.period());
        budget.setStartDate(request.period() == BudgetPeriod.CUSTOM ? request.startDate() : null);
        budget.setEndDate(request.period() == BudgetPeriod.CUSTOM ? request.endDate() : null);
        budget.setAlertThresholdPercent(request.alertThresholdPercent() == null ? 80 : request.alertThresholdPercent());
        budget.setActive(request.active() == null || request.active());
    }

    private Budget owned(Long userId, Long id) {
        return budgetRepository.findOwned(id, userId).orElseThrow(() -> new ResourceNotFoundException("Budget", id));
    }
}
