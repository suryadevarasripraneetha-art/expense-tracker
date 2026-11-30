package com.expensetracker.income;

import com.expensetracker.common.DateRanges;
import com.expensetracker.common.Money;
import com.expensetracker.common.exception.ResourceNotFoundException;
import com.expensetracker.common.web.PageResponse;
import com.expensetracker.common.web.SortValidator;
import com.expensetracker.income.dto.IncomeRequest;
import com.expensetracker.income.dto.IncomeResponse;
import com.expensetracker.user.UserRepository;
import com.expensetracker.config.CacheConfig;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;

@Service
public class IncomeService {

    private static final Set<String> SORTABLE = Set.of("receivedOn", "amount", "source", "createdAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("receivedOn"), Sort.Order.desc("id"));

    private final IncomeRepository incomeRepository;
    private final UserRepository userRepository;

    public IncomeService(IncomeRepository incomeRepository, UserRepository userRepository) {
        this.incomeRepository = incomeRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<IncomeResponse> list(Long userId, LocalDate from, LocalDate to, Pageable pageable) {
        DateRanges.requireOrdered(from, to);
        Pageable page = SortValidator.allowOnly(pageable, SORTABLE, DEFAULT_SORT);
        return PageResponse.from(
                incomeRepository.findForUser(userId, DateRanges.fromOrEarliest(from), DateRanges.toOrLatest(to), page),
                IncomeResponse::from);
    }

    @Transactional(readOnly = true)
    public IncomeResponse get(Long userId, Long id) {
        return IncomeResponse.from(owned(userId, id));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // totals changed
    public IncomeResponse create(Long userId, IncomeRequest request) {
        Income income = new Income(userRepository.getReferenceById(userId), Money.of(request.amount()),
                request.source().trim(), request.receivedOn(), trimToNull(request.note()));
        return IncomeResponse.from(incomeRepository.save(income));
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // totals changed
    public IncomeResponse update(Long userId, Long id, IncomeRequest request) {
        Income income = owned(userId, id);
        income.setAmount(Money.of(request.amount()));
        income.setSource(request.source().trim());
        income.setReceivedOn(request.receivedOn());
        income.setNote(trimToNull(request.note()));
        return IncomeResponse.from(income);
    }

    @Transactional
    @CacheEvict(cacheNames = CacheConfig.ANALYSIS_CACHE, allEntries = true) // totals changed
    public void delete(Long userId, Long id) {
        incomeRepository.delete(owned(userId, id));
    }

    private Income owned(Long userId, Long id) {
        return incomeRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Income", id));
    }

    static String trimToNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
