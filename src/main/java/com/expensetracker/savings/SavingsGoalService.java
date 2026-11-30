package com.expensetracker.savings;

import com.expensetracker.common.Money;
import com.expensetracker.common.exception.BusinessException;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.savings.dto.ContributionRequest;
import com.expensetracker.savings.dto.SavingsGoalRequest;
import com.expensetracker.savings.dto.SavingsGoalResponse;
import com.expensetracker.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class SavingsGoalService {

    private final SavingsGoalRepository repository;
    private final UserRepository userRepository;
    private final Clock clock;

    public SavingsGoalService(SavingsGoalRepository repository, UserRepository userRepository, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SavingsGoalResponse> list(Long userId) {
        LocalDate today = LocalDate.now(clock);
        return repository.findByUserIdOrderByTargetDateAscNameAsc(userId).stream()
                .map(goal -> toResponse(goal, today))
                .toList();
    }

    @Transactional(readOnly = true)
    public SavingsGoalResponse get(Long userId, Long id) {
        return toResponse(owned(userId, id), LocalDate.now(clock));
    }

    @Transactional
    public SavingsGoalResponse create(Long userId, SavingsGoalRequest request) {
        SavingsGoal goal = new SavingsGoal(userRepository.getReferenceById(userId), request.name().trim(),
                Money.of(request.targetAmount()), request.targetDate());
        return toResponse(repository.save(goal), LocalDate.now(clock));
    }

    @Transactional
    public SavingsGoalResponse update(Long userId, Long id, SavingsGoalRequest request) {
        SavingsGoal goal = owned(userId, id);
        goal.setName(request.name().trim());
        goal.setTargetAmount(Money.of(request.targetAmount()));
        goal.setTargetDate(request.targetDate());
        return toResponse(goal, LocalDate.now(clock));
    }

    @Transactional
    public void delete(Long userId, Long id) {
        repository.delete(owned(userId, id));
    }

    @Transactional
    public SavingsGoalResponse contribute(Long userId, Long id, ContributionRequest request) {
        if (request.amount().signum() == 0) {
            throw new BusinessException("Amount must not be zero");
        }
        SavingsGoal goal = owned(userId, id);
        BigDecimal newSaved = goal.getSavedAmount().add(Money.of(request.amount()));
        if (newSaved.signum() < 0) {
            throw new BusinessException("You can't withdraw more than the " + Money.format(goal.getSavedAmount()) + " saved");
        }
        goal.setSavedAmount(newSaved);
        return toResponse(goal, LocalDate.now(clock));
    }

    /** Progress maths for one goal on a given day. Public: the monthly report uses it too. */
    public static SavingsGoalResponse toResponse(SavingsGoal goal, LocalDate today) {
        BigDecimal saved = Money.of(goal.getSavedAmount());
        BigDecimal target = goal.getTargetAmount();
        BigDecimal remaining = Money.of(target.subtract(saved).max(BigDecimal.ZERO)); // always 2 decimals, e.g. 0.00
        BigDecimal progress = Money.percent(saved, target).min(BigDecimal.valueOf(100).setScale(1));

        Long monthsLeft = null;
        BigDecimal monthlyNeeded = null;
        boolean overdue = false;
        if (goal.getTargetDate() != null && !goal.isCompleted()) {
            if (goal.getTargetDate().isBefore(today)) {
                overdue = true;
            } else {
                long days = ChronoUnit.DAYS.between(today, goal.getTargetDate());
                monthsLeft = Math.max(1, (days + 29) / 30);              // round up, at least one month
                monthlyNeeded = remaining.divide(BigDecimal.valueOf(monthsLeft), 2, RoundingMode.CEILING);
            }
        }
        return new SavingsGoalResponse(goal.getId(), goal.getName(), target, saved, remaining, progress,
                goal.isCompleted(), goal.getTargetDate(), monthsLeft, monthlyNeeded, overdue);
    }

    private SavingsGoal owned(Long userId, Long id) {
        return repository.findByIdAndUserId(id, userId).orElseThrow(() -> new ResourceNotFoundException("Savings goal", id));
    }
}
