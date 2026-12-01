package com.expensetracker.admin;

import com.expensetracker.budget.BudgetRepository;
import com.expensetracker.common.Money;
import com.expensetracker.expense.ExpenseRepository;
import com.expensetracker.recurring.RecurringExpenseRepository;
import com.expensetracker.savings.SavingsGoalRepository;
import com.expensetracker.user.UserRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;

/** Admin dashboard numbers. Counts only: no personal data leaves this endpoint. */
@Tag(name = "Admin: statistics")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('ADMIN')")
@RestController
public class AdminStatsController {

    private final UserRepository users;
    private final ExpenseRepository expenses;
    private final BudgetRepository budgets;
    private final SavingsGoalRepository goals;
    private final RecurringExpenseRepository recurring;
    private final Clock clock;

    public AdminStatsController(UserRepository users, ExpenseRepository expenses, BudgetRepository budgets,
                                SavingsGoalRepository goals, RecurringExpenseRepository recurring, Clock clock) {
        this.users = users;
        this.expenses = expenses;
        this.budgets = budgets;
        this.goals = goals;
        this.recurring = recurring;
        this.clock = clock;
    }

    public record AdminStats(long totalUsers, long enabledUsers, long verifiedUsers, long newUsersLast30Days,
                             long totalExpenses, BigDecimal expensesThisMonthTotal, long totalBudgets,
                             long totalSavingsGoals, long activeRecurringExpenses) {
    }

    @Operation(summary = "App-wide statistics")
    @GetMapping("/api/admin/stats")
    @Transactional(readOnly = true)
    public AdminStats stats() {
        YearMonth month = YearMonth.now(clock);
        return new AdminStats(
                users.count(), users.countByEnabledTrue(), users.countByEmailVerifiedTrue(),
                users.countByCreatedAtAfter(Instant.now(clock).minus(Duration.ofDays(30))),
                expenses.count(), Money.of(expenses.sumAllBetween(month.atDay(1), month.atEndOfMonth())),
                budgets.count(), goals.count(), recurring.countByActiveTrue());
    }
}
