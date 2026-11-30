package com.expensetracker.recurring;

import com.expensetracker.common.Money;
import com.expensetracker.expense.ExpenseService;
import com.expensetracker.expense.dto.ExpenseRequest;
import com.expensetracker.notification.NotificationService;
import com.expensetracker.notification.NotificationType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Creates the due expenses for ONE recurring item, in its own transaction
 * (REQUIRES_NEW): if one item fails, the others still go through.
 * <p>
 * It's a separate bean so that calls from RecurringExpenseService pass through the
 * Spring proxy; a call to a method in the same class would skip @Transactional.
 */
@Component
public class RecurringExpenseProcessor {

    /** Safety net against an endless loop (e.g. weekly item, app off for years). */
    private static final int MAX_PER_RUN = 400;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);

    private final RecurringExpenseRepository repository;
    private final ExpenseService expenseService;
    private final NotificationService notificationService;

    public RecurringExpenseProcessor(RecurringExpenseRepository repository, ExpenseService expenseService,
                                     NotificationService notificationService) {
        this.repository = repository;
        this.expenseService = expenseService;
        this.notificationService = notificationService;
    }

    /** Returns how many expenses were created. Catches up on missed days (app was off). */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int processOne(Long recurringId, LocalDate today) {
        RecurringExpense r = repository.findWithDetails(recurringId).orElse(null);
        if (r == null || !r.isActive()) {
            return 0;
        }
        Long userId = r.getUser().getId();
        LocalDate first = r.getNextRunDate();
        int created = 0;
        while (r.isActive() && !r.getNextRunDate().isAfter(today) && !r.isFinishedAt(r.getNextRunDate())
                && created < MAX_PER_RUN) {
            // Goes through the normal expense logic: budget alerts, notifications and cache eviction included.
            expenseService.create(userId, new ExpenseRequest(r.getAmount(), r.getCategory().getId(),
                    r.getNextRunDate(), r.getDescription(), r.getPaymentMethod()));
            r.advance();
            created++;
        }
        if (r.isFinishedAt(r.getNextRunDate())) {
            r.setActive(false);
        }
        if (created > 0) {
            String when = created == 1 ? "on " + DAY.format(first) : created + " times since " + DAY.format(first);
            notificationService.notify(userId, NotificationType.RECURRING_EXPENSE,
                    "Recurring expense added: " + r.getDescription(),
                    "%s of %s was added %s.".formatted(r.getDescription(), Money.format(r.getAmount()), when), null);
        }
        return created;
    }
}
