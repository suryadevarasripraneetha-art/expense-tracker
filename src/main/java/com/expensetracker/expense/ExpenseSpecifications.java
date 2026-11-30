package com.expensetracker.expense;

import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Each method is one reusable WHERE condition. {@link #matching} combines only
 * the filters the user actually sent, e.g. ?categoryId=3&minAmount=500 becomes
 * "WHERE user_id = ? AND category_id = 3 AND amount >= 500".
 */
public final class ExpenseSpecifications {

    private ExpenseSpecifications() {
    }

    public static Specification<Expense> matching(Long userId, ExpenseFilter filter) {
        List<Specification<Expense>> specs = new ArrayList<>();
        specs.add(ownedBy(userId)); // always: users only ever see their own expenses
        if (filter.from() != null) specs.add(spentOnOrAfter(filter.from()));
        if (filter.to() != null) specs.add(spentOnOrBefore(filter.to()));
        if (filter.categoryId() != null) specs.add(inCategory(filter.categoryId()));
        if (filter.minAmount() != null) specs.add(amountAtLeast(filter.minAmount()));
        if (filter.maxAmount() != null) specs.add(amountAtMost(filter.maxAmount()));
        if (filter.paymentMethod() != null) specs.add(paidWith(filter.paymentMethod()));
        if (filter.q() != null && !filter.q().isBlank()) specs.add(descriptionContains(filter.q()));
        return Specification.allOf(specs);
    }

    static Specification<Expense> ownedBy(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("user").get("id"), userId);
    }

    static Specification<Expense> spentOnOrAfter(LocalDate from) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("spentOn"), from);
    }

    static Specification<Expense> spentOnOrBefore(LocalDate to) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("spentOn"), to);
    }

    static Specification<Expense> inCategory(Long categoryId) {
        return (root, query, cb) -> cb.equal(root.get("category").get("id"), categoryId);
    }

    static Specification<Expense> amountAtLeast(BigDecimal min) {
        return (root, query, cb) -> cb.greaterThanOrEqualTo(root.get("amount"), min);
    }

    static Specification<Expense> amountAtMost(BigDecimal max) {
        return (root, query, cb) -> cb.lessThanOrEqualTo(root.get("amount"), max);
    }

    static Specification<Expense> paidWith(PaymentMethod method) {
        return (root, query, cb) -> cb.equal(root.get("paymentMethod"), method);
    }

    /** Case-insensitive "contains". % and _ typed by the user are escaped so they match literally. */
    static Specification<Expense> descriptionContains(String text) {
        String escaped = text.trim().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return (root, query, cb) -> cb.like(cb.lower(root.get("description")), "%" + escaped + "%", '\\');
    }
}
