package com.expensetracker.category;

import com.expensetracker.budget.BudgetRepository;
import com.expensetracker.category.dto.CategoryRequest;
import com.expensetracker.category.dto.CategoryResponse;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.config.CacheConfig;
import com.expensetracker.expense.ExpenseRepository;
import com.expensetracker.recurring.RecurringExpenseRepository;
import com.expensetracker.user.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    static final String DEFAULT_COLOR = "#6c757d";

    private final CategoryRepository categoryRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetRepository budgetRepository;
    private final RecurringExpenseRepository recurringExpenseRepository;
    private final UserRepository userRepository;

    public CategoryService(CategoryRepository categoryRepository, ExpenseRepository expenseRepository,
                           BudgetRepository budgetRepository, RecurringExpenseRepository recurringExpenseRepository,
                           UserRepository userRepository) {
        this.categoryRepository = categoryRepository;
        this.expenseRepository = expenseRepository;
        this.budgetRepository = budgetRepository;
        this.recurringExpenseRepository = recurringExpenseRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> list(Long userId) {
        return categoryRepository.findVisible(userId).stream().map(CategoryResponse::from).toList();
    }

    @Transactional
    public CategoryResponse create(Long userId, CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsVisibleByName(name, userId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "A category named '" + name + "' already exists");
        }
        // getReferenceById: a lazy proxy holding just the id, so no SELECT for the user is needed.
        Category category = new Category(userRepository.getReferenceById(userId), name, colorOrDefault(request.color()));
        return CategoryResponse.from(categoryRepository.save(category));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // cached reports show category names
    public CategoryResponse update(Long userId, Long categoryId, CategoryRequest request) {
        Category category = ownCategory(userId, categoryId);
        String name = request.name().trim();
        if (categoryRepository.existsVisibleByNameExcluding(name, userId, categoryId)) {
            throw new BusinessException(HttpStatus.CONFLICT, "A category named '" + name + "' already exists");
        }
        category.setName(name);
        category.setColor(colorOrDefault(request.color()));
        return CategoryResponse.from(category);
    }

    @Transactional
    public void delete(Long userId, Long categoryId) {
        Category category = ownCategory(userId, categoryId);
        long used = expenseRepository.countByCategoryId(categoryId);
        if (used > 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Category is used by " + used + " expense(s). Move or delete them first.");
        }
        long budgets = budgetRepository.countByCategoryId(categoryId);
        if (budgets > 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Category is used by " + budgets + " budget(s). Change or delete them first.");
        }
        long recurring = recurringExpenseRepository.countByCategoryId(categoryId);
        if (recurring > 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Category is used by " + recurring + " recurring expense(s). Change or delete them first.");
        }
        categoryRepository.delete(category);
    }

    /** For other services: a category this user may put expenses in (default or own). */
    @Transactional(readOnly = true)
    public Category usableCategory(Long userId, Long categoryId) {
        return categoryRepository.findVisibleById(categoryId, userId)
                .orElseThrow(() -> new BusinessException("Unknown category: " + categoryId));
    }

    private Category ownCategory(Long userId, Long categoryId) {
        Category category = categoryRepository.findVisibleById(categoryId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Category", categoryId));
        if (category.isDefault()) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Default categories can't be changed or deleted");
        }
        return category;
    }

    private static String colorOrDefault(String color) {
        return (color == null || color.isBlank()) ? DEFAULT_COLOR : color.toLowerCase();
    }
}
