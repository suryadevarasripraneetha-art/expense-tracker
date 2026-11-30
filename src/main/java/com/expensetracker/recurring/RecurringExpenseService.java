package com.expensetracker.recurring;

import com.expensetracker.category.CategoryService;
import com.expensetracker.common.Money;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.recurring.dto.RecurringExpenseRequest;
import com.expensetracker.recurring.dto.RecurringExpenseResponse;
import com.expensetracker.user.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
public class RecurringExpenseService {

    private final RecurringExpenseRepository repository;
    private final RecurringExpenseProcessor processor;
    private final CategoryService categoryService;
    private final UserRepository userRepository;
    private final Clock clock;

    public RecurringExpenseService(RecurringExpenseRepository repository, RecurringExpenseProcessor processor,
                                   CategoryService categoryService, UserRepository userRepository, Clock clock) {
        this.repository = repository;
        this.processor = processor;
        this.categoryService = categoryService;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<RecurringExpenseResponse> list(Long userId) {
        return repository.findAllForUser(userId).stream().map(RecurringExpenseResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public RecurringExpenseResponse get(Long userId, Long id) {
        return RecurringExpenseResponse.from(owned(userId, id));
    }

    @Transactional
    public Long create(Long userId, RecurringExpenseRequest request) {
        RecurringExpense r = new RecurringExpense(userRepository.getReferenceById(userId));
        apply(userId, r, request);
        r.scheduleFrom(LocalDate.now(clock));
        return repository.save(r).getId();
    }

    @Transactional
    public void update(Long userId, Long id, RecurringExpenseRequest request) {
        RecurringExpense r = owned(userId, id);
        boolean scheduleChanged = r.getFrequency() != request.frequency() || !r.getStartDate().equals(request.startDate());
        apply(userId, r, request);
        if (scheduleChanged) {
            r.scheduleFrom(LocalDate.now(clock));
        }
    }

    @Transactional
    public void delete(Long userId, Long id) {
        repository.delete(owned(userId, id)); // expenses already created stay
    }

    /** After create/update: if an occurrence is due today, create it right away instead of waiting for tonight's job. */
    public void runIfDue(Long userId, Long id) {
        LocalDate today = LocalDate.now(clock);
        RecurringExpense r = repository.findOwned(id, userId).orElseThrow(() -> new ResourceNotFoundException("Recurring expense", id));
        if (r.isActive() && !r.getNextRunDate().isAfter(today)) {
            processor.processOne(id, today);
        }
    }

    /** The daily job: every due item, each in its own transaction. One failure doesn't stop the rest. */
    public int processDue(LocalDate today) {
        int created = 0;
        for (Long id : repository.findDueIds(today)) {
            try {
                created += processor.processOne(id, today);
            } catch (Exception e) {
                log.error("Recurring expense {} failed: {}", id, e.getMessage(), e);
            }
        }
        return created;
    }

    private void apply(Long userId, RecurringExpense r, RecurringExpenseRequest request) {
        r.setAmount(Money.of(request.amount()));
        r.setCategory(categoryService.usableCategory(userId, request.categoryId()));
        r.setDescription(request.description().trim());
        r.setPaymentMethod(request.paymentMethod());
        r.setFrequency(request.frequency());
        r.setStartDate(request.startDate());
        r.setEndDate(request.endDate());
        r.setActive(request.active() == null || request.active());
    }

    private RecurringExpense owned(Long userId, Long id) {
        return repository.findOwned(id, userId).orElseThrow(() -> new ResourceNotFoundException("Recurring expense", id));
    }
}
