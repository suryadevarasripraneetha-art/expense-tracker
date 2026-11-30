package com.expensetracker.report;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ReportSnapshotRepository extends MongoRepository<ReportSnapshot, String> {

    boolean existsByUserIdAndMonth(Long userId, String month);

    Optional<ReportSnapshot> findByUserIdAndMonth(Long userId, String month);

    /** Projection: only month + generatedAt are loaded, not the big nested report. */
    @Query(value = "{ 'userId': ?0 }", fields = "{ 'month': 1, 'generatedAt': 1, 'emailed': 1 }", sort = "{ 'month': -1 }")
    List<ReportSnapshot> findSummariesByUserId(Long userId);
}
