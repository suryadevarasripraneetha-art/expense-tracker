package com.expensetracker.notification;

import com.expensetracker.budget.AlertLevel;
import com.expensetracker.budget.dto.BudgetAlert;
import com.expensetracker.budget.event.BudgetAlertsRaised;
import com.expensetracker.mail.EmailTemplates;
import com.expensetracker.mail.MailService;
import com.expensetracker.user.UserRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Turns budget alerts into notifications (and, the first time a budget is exceeded
 * in a period, an email). Runs after the expense is committed, in the background.
 * <p>
 * The popup still comes from the HTTP response; this is the lasting record and the
 * email for when the user isn't looking at the app.
 */
@Component
public class BudgetAlertNotifier {

    private final NotificationService notificationService;
    private final MailService mailService;
    private final EmailTemplates templates;
    private final UserRepository userRepository;

    public BudgetAlertNotifier(NotificationService notificationService, MailService mailService,
                               EmailTemplates templates, UserRepository userRepository) {
        this.notificationService = notificationService;
        this.mailService = mailService;
        this.templates = templates;
        this.userRepository = userRepository;
    }

    @Async
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public void onBudgetAlerts(BudgetAlertsRaised event) {
        for (BudgetAlert alert : event.alerts()) {
            boolean exceeded = alert.level() == AlertLevel.EXCEEDED;
            // One notification per budget, period and level: no spam on every further expense.
            String dedupKey = "budget:%d:%s:%s".formatted(alert.budgetId(), alert.periodStart(), alert.level());
            boolean isNew = notificationService.notify(event.userId(),
                    exceeded ? NotificationType.BUDGET_EXCEEDED : NotificationType.BUDGET_WARNING,
                    exceeded ? "Budget exceeded: " + alert.budgetName() : "Budget warning: " + alert.budgetName(),
                    alert.message(), dedupKey);
            if (isNew && exceeded) {
                userRepository.findById(event.userId()).ifPresent(user ->
                        mailService.send(templates.budgetExceeded(user.getEmail(), user.getFullName(), alert)));
            }
        }
    }
}
