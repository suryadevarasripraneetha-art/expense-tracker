package com.expensetracker.income;

import com.expensetracker.common.web.PageResponse;
import com.expensetracker.income.dto.IncomeRequest;
import com.expensetracker.income.dto.IncomeResponse;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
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

@Tag(name = "Income", description = "Money coming in")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/incomes")
public class IncomeController {

    private final IncomeService incomeService;

    public IncomeController(IncomeService incomeService) {
        this.incomeService = incomeService;
    }

    @Operation(summary = "List my income", description = "Optional ?from=2026-11-01&to=2026-11-30, paging ?page=0&size=20&sort=amount,desc")
    @GetMapping
    public PageResponse<IncomeResponse> list(@CurrentUserId Long userId,
                                             @RequestParam(required = false) LocalDate from,
                                             @RequestParam(required = false) LocalDate to,
                                             Pageable pageable) {
        return incomeService.list(userId, from, to, pageable);
    }

    @Operation(summary = "One income entry")
    @GetMapping("/{id}")
    public IncomeResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
        return incomeService.get(userId, id);
    }

    @Operation(summary = "Record income")
    @PostMapping
    public ResponseEntity<IncomeResponse> create(@CurrentUserId Long userId, @Valid @RequestBody IncomeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(incomeService.create(userId, request));
    }

    @Operation(summary = "Change an income entry")
    @PutMapping("/{id}")
    public IncomeResponse update(@CurrentUserId Long userId, @PathVariable Long id, @Valid @RequestBody IncomeRequest request) {
        return incomeService.update(userId, id, request);
    }

    @Operation(summary = "Delete an income entry")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable Long id) {
        incomeService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
