package com.expensetracker.savings;

import com.expensetracker.savings.dto.ContributionRequest;
import com.expensetracker.savings.dto.SavingsGoalRequest;
import com.expensetracker.savings.dto.SavingsGoalResponse;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Savings goals")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/savings-goals")
public class SavingsGoalController {

    private final SavingsGoalService service;

    public SavingsGoalController(SavingsGoalService service) {
        this.service = service;
    }

    @Operation(summary = "My savings goals with progress")
    @GetMapping
    public List<SavingsGoalResponse> list(@CurrentUserId Long userId) {
        return service.list(userId);
    }

    @Operation(summary = "One goal")
    @GetMapping("/{id}")
    public SavingsGoalResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
        return service.get(userId, id);
    }

    @Operation(summary = "Create a goal")
    @PostMapping
    public ResponseEntity<SavingsGoalResponse> create(@CurrentUserId Long userId, @Valid @RequestBody SavingsGoalRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(userId, request));
    }

    @Operation(summary = "Change a goal")
    @PutMapping("/{id}")
    public SavingsGoalResponse update(@CurrentUserId Long userId, @PathVariable Long id, @Valid @RequestBody SavingsGoalRequest request) {
        return service.update(userId, id, request);
    }

    @Operation(summary = "Delete a goal")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable Long id) {
        service.delete(userId, id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Deposit (positive) or withdraw (negative)")
    @PostMapping("/{id}/contributions")
    public SavingsGoalResponse contribute(@CurrentUserId Long userId, @PathVariable Long id,
                                          @Valid @RequestBody ContributionRequest request) {
        return service.contribute(userId, id, request);
    }
}
