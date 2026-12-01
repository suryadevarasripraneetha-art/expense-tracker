package com.expensetracker.expense;

import com.expensetracker.common.web.PageResponse;
import com.expensetracker.expense.dto.ExpenseRequest;
import com.expensetracker.expense.dto.ExpenseResponse;
import com.expensetracker.expense.dto.ExpenseSavedResponse;
import com.expensetracker.security.CurrentUserId;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;

@Tag(name = "Expenses", description = "Money going out")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final ExpenseExportService exportService;

    public ExpenseController(ExpenseService expenseService, ExpenseExportService exportService) {
        this.expenseService = expenseService;
        this.exportService = exportService;
    }

    @Operation(summary = "Search my expenses",
            description = "All filters optional: from, to, categoryId, minAmount, maxAmount, paymentMethod, q (text). "
                    + "Paging: page, size, sort=amount,desc")
    @GetMapping
    public PageResponse<ExpenseResponse> search(@CurrentUserId Long userId,
                                                @ParameterObject ExpenseFilter filter,
                                                @ParameterObject Pageable pageable) {
        return expenseService.search(userId, filter, pageable);
    }

    @Operation(summary = "Download as CSV", description = "Same filters as the search (no paging). Opens in Excel / Google Sheets.")
    @GetMapping(value = "/export.csv", produces = "text/csv")
    public ResponseEntity<byte[]> exportCsv(@CurrentUserId Long userId, @ParameterObject ExpenseFilter filter) {
        byte[] csv = exportService.exportCsv(userId, filter).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("expenses.csv").build().toString())
                .body(csv);
    }

    @Operation(summary = "One expense")
    @GetMapping("/{id}")
    public ExpenseResponse get(@CurrentUserId Long userId, @PathVariable Long id) {
        return expenseService.get(userId, id);
    }

    @Operation(summary = "Record an expense",
            description = "Response contains the expense and 'alerts' for budgets now at WARNING or EXCEEDED.")
    @PostMapping
    public ResponseEntity<ExpenseSavedResponse> create(@CurrentUserId Long userId, @Valid @RequestBody ExpenseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(expenseService.create(userId, request));
    }

    @Operation(summary = "Change an expense", description = "Also returns budget alerts.")
    @PutMapping("/{id}")
    public ExpenseSavedResponse update(@CurrentUserId Long userId, @PathVariable Long id, @Valid @RequestBody ExpenseRequest request) {
        return expenseService.update(userId, id, request);
    }

    @Operation(summary = "Delete an expense")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@CurrentUserId Long userId, @PathVariable Long id) {
        expenseService.delete(userId, id);
        return ResponseEntity.noContent().build();
    }
}
