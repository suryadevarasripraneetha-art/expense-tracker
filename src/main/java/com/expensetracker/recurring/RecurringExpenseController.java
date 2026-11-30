package com.expensetracker.recurring;

import com.expensetracker.recurring.dto.RecurringExpenseRequest;
import com.expensetracker.recurring.dto.RecurringExpenseResponse;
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

@Tag(name = "Recurring expenses", description = "Rent, subscriptions... added automatically every day at 00:05")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/recurring-expenses")
public class RecurringExpenseController {

    private final RecurringExpenseService service;

    public RecurringExpenseController(RecurringExpenseService service) {
        this.service = service;
    }

    @Operation(summary = "My recurring expenses")
    @GetMapping
    public List<RecurringExpenseResponse> list(@CurrentUserId Long userId) {
        return service.list(userId);
    }

    @Operation(summary = "One recurring expense")
    @GetMapping("/{id}")
    public RecurringExpenseResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
        return service.get(userId, id);
    }

    @Operation(summary = "Create", description = "Occurrences before today aren't created. One due today is created immediately.")
    @PostMapping
    public ResponseEntity<RecurringExpenseResponse> create(@CurrentUserId Long userId, @Valid @RequestBody RecurringExpenseRequest request) {
        Long id = service.create(userId, request);   // committed first...
        service.runIfDue(userId, id);                 // ...then processed in its own transaction
        return ResponseEntity.status(HttpStatus.CREATED).body(service.get(userId, id));
    }

    @Operation(summary = "Change", description = "Changing the start date or frequency restarts the schedule from today")
    @PutMapping("/{id}")
    public RecurringExpenseResponse update(@CurrentUserId Long userId, @PathVariable Long id, @Valid @RequestBody RecurringExpenseRequest request) {
        service.update(userId, id, request);
        service.runIfDue(userId, id);
        return service.get(userId, id);
    }

    @Operation(summary = "Delete", description = "Expenses already created are kept")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable Long id) {
        service.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
