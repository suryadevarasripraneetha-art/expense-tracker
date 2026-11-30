package com.expensetracker.expense;

import com.expensetracker.budget.BudgetService;
import com.expensetracker.budget.dto.BudgetAlert;
import com.expensetracker.budget.event.BudgetAlertsRaised;
import com.expensetracker.category.Category;
import com.expensetracker.category.CategoryService;
import com.expensetracker.common.DateRanges;
import com.expensetracker.common.Money;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.common.web.PageResponse;
import com.expensetracker.common.web.SortValidator;
import com.expensetracker.expense.dto.ExpenseRequest;
import com.expensetracker.expense.dto.ExpenseResponse;
import com.expensetracker.expense.dto.ExpenseSavedResponse;
import com.expensetracker.user.UserRepository;
import com.expensetracker.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class ExpenseService {

    private static final Set<String> SORTABLE = Set.of("spentOn", "amount", "description", "createdAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("spentOn"), Sort.Order.desc("id"));

    private final ExpenseRepository expenseRepository;
    private final CategoryService categoryService;
    private final BudgetService budgetService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher events;

    public ExpenseService(ExpenseRepository expenseRepository, CategoryService categoryService,
                          BudgetService budgetService, UserRepository userRepository, ApplicationEventPublisher events) {
        this.expenseRepository = expenseRepository;
        this.categoryService = categoryService;
        this.budgetService = budgetService;
        this.userRepository = userRepository;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public PageResponse<ExpenseResponse> search(Long userId, ExpenseFilter filter, Pageable pageable) {
        DateRanges.requireOrdered(filter.from(), filter.to());
        if (filter.minAmount() != null && filter.maxAmount() != null
                && filter.minAmount().compareTo(filter.maxAmount()) > 0) {
            throw new BusinessException("'minAmount' must not be greater than 'maxAmount'");
        }
        Pageable page = SortValidator.allowOnly(pageable, SORTABLE, DEFAULT_SORT);
        return PageResponse.from(expenseRepository.findAll(ExpenseSpecifications.matching(userId, filter), page),
                ExpenseResponse::from);
    }

    @Transactional(readOnly = true)
    public ExpenseResponse get(Long userId, Long id) {
        return ExpenseResponse.from(owned(userId, id));
    }

    /**
     * Saves the expense, then checks budgets in the SAME transaction. Hibernate
     * flushes the new row before running the SUM query (flush mode AUTO), so the
     * totals already include this expense.
     */
    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // totals changed
    public ExpenseSavedResponse create(Long userId, ExpenseRequest request) {
        Category category = categoryService.usableCategory(userId, request.categoryId());
        Expense expense = expenseRepository.save(new Expense(userRepository.getReferenceById(userId), category,
                Money.of(request.amount()), request.spentOn(), request.description().trim(), request.paymentMethod()));
        return withAlerts(userId, expense);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // totals changed
    public ExpenseSavedResponse update(Long userId, Long id, ExpenseRequest request) {
        Expense expense = owned(userId, id);
        expense.setCategory(categoryService.usableCategory(userId, request.categoryId()));
        expense.setAmount(Money.of(request.amount()));
        expense.setSpentOn(request.spentOn());
        expense.setDescription(request.description().trim());
        expense.setPaymentMethod(request.paymentMethod());
        return withAlerts(userId, expense);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // totals changed
    public void delete(Long userId, Long id) {
        expenseRepository.delete(owned(userId, id));
    }

    /** Budget check + event for notifications/emails (handled after commit, in the background). */
    private ExpenseSavedResponse withAlerts(Long userId, Expense expense) {
        List<BudgetAlert> alerts = budgetService.alertsFor(userId, expense);
        if (!alerts.isEmpty()) {
            events.publishEvent(new BudgetAlertsRaised(userId, alerts));
        }
        return new ExpenseSavedResponse(ExpenseResponse.from(expense), alerts);
    }

    private Expense owned(Long userId, Long id) {
        return expenseRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Expense", id));
    }
}
