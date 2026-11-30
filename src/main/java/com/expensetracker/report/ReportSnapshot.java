package com.expensetracker.report;

import com.expensetracker.analysis.dto.MonthlyReport;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

/**
 * A saved monthly report. The whole nested MonthlyReport (summary, categories,
 * trend, budgets, goals, highlights) is stored as ONE document: a natural fit for
 * MongoDB, where in SQL it would need many tables or a JSON column.
 * <p>
 * The unique index makes generating the same month twice impossible (idempotent job).
 */
@Getter
@Setter
@NoArgsConstructor
@Document("monthly_reports")
@CompoundIndex(name = "user_month", def = "{'userId': 1, 'month': 1}", unique = true)
public class ReportSnapshot {

    @Id
    private String id;

    private Long userId;
    private String month;          // "2026-11"
    private Instant generatedAt;
    private boolean emailed;
    private MonthlyReport report;
}
