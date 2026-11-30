package com.expensetracker.budget;

import com.expensetracker.budget.dto.BudgetRequest;
import com.expensetracker.budget.dto.BudgetResponse;
import com.expensetracker.budget.dto.BudgetStatus;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Budgets", description = "Spending limits and alerts")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @Operation(summary = "My budgets")
    @GetMapping
    public List<BudgetResponse> list(@CurrentUserId Long userId) {
        return budgetService.list(userId);
    }

    @Operation(summary = "How each budget is doing", description = "Spent / remaining / level for the period containing ?date= (default today)")
    @GetMapping("/status")
    public List<BudgetStatus> status(@CurrentUserId Long userId, @RequestParam(required = false) LocalDate date) {
        return budgetService.statuses(userId, date);
    }

    @Operation(summary = "One budget")
    @GetMapping("/{id}")
    public BudgetResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
        return budgetService.get(userId, id);
    }

    @Operation(summary = "Create a budget", description = "period: WEEKLY, MONTHLY or CUSTOM (with startDate/endDate)")
    @PostMapping
    public ResponseEntity<BudgetResponse> create(@CurrentUserId Long userId, @Valid @RequestBody BudgetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(budgetService.create(userId, request));
    }

    @Operation(summary = "Change a budget")
    @PutMapping("/{id}")
    public BudgetResponse update(@CurrentUserId Long userId, @PathVariable Long id, @Valid @RequestBody BudgetRequest request) {
        return budgetService.update(userId, id, request);
    }

    @Operation(summary = "Delete a budget")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable Long id) {
        budgetService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
