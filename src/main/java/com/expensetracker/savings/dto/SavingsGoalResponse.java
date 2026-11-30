package com.expensetracker.savings.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * @param monthlyNeeded how much to save per month to reach the target by targetDate
 *                      (null without a target date, or when already completed)
 * @param overdue       target date has passed and the goal isn't reached
 */
public record SavingsGoalResponse(Long id, String name, BigDecimal targetAmount, BigDecimal savedAmount,
                                  BigDecimal remaining, BigDecimal progressPercent, boolean completed,
                                  LocalDate targetDate, Long monthsLeft, BigDecimal monthlyNeeded, boolean overdue) {
}
