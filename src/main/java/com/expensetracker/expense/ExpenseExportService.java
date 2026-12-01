package com.expensetracker.expense;

import com.expensetracker.common.CsvWriter;
import com.expensetracker.common.DateRanges;
import com.expensetracker.common.exception.BusinessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Exports the user's (filtered) expenses as a CSV spreadsheet. */
@Service
public class ExpenseExportService {

    /** Keeps one export from loading an unlimited number of rows into memory. */
    static final int MAX_ROWS = 10_000;

    private final ExpenseRepository repository;

    public ExpenseExportService(ExpenseRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public String exportCsv(Long userId, ExpenseFilter filter) {
        DateRanges.requireOrdered(filter.from(), filter.to());
        Page<Expense> page = repository.findAll(ExpenseSpecifications.matching(userId, filter),
                PageRequest.of(0, MAX_ROWS, Sort.by(Sort.Order.asc("spentOn"), Sort.Order.asc("id"))));
        if (page.getTotalElements() > MAX_ROWS) {
            throw new BusinessException("Too many expenses to export (" + page.getTotalElements()
                    + "). Please narrow the date range to at most " + MAX_ROWS + " rows.");
        }

        StringBuilder csv = new StringBuilder(CsvWriter.UTF8_BOM);
        csv.append(CsvWriter.row(List.of("Date", "Description", "Category", "Payment method", "Amount")));
        for (Expense e : page.getContent()) {
            csv.append(CsvWriter.row(List.of(
                    e.getSpentOn().toString(),                       // ISO date: sorts correctly, Excel understands it
                    e.getDescription(),
                    e.getCategory().getName(),
                    e.getPaymentMethod() == null ? "" : e.getPaymentMethod().name(),
                    e.getAmount().toPlainString())));                // plain number, no thousands separators
        }
        return csv.toString();
    }
}
