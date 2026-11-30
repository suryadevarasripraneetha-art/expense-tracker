package com.expensetracker.common.web;

import com.expensetracker.common.exception.BusinessException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.Set;

/**
 * Clients choose sorting with ?sort=amount,desc. Only allow known fields:
 * otherwise a typo becomes a 500 error, and sorting by hidden fields could leak data.
 */
public final class SortValidator {

    private SortValidator() {
    }

    public static Pageable allowOnly(Pageable pageable, Set<String> allowed, Sort defaultSort) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowed.contains(order.getProperty())) {
                throw new BusinessException("Can't sort by '" + order.getProperty() + "'. Allowed: " + String.join(", ", allowed));
            }
        }
        if (pageable.getSort().isUnsorted()) {
            return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), defaultSort);
        }
        return pageable;
    }
}
