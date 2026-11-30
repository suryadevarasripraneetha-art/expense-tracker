package com.expensetracker;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/** Smoke test: the whole Spring application starts against the local *test* databases. */
@SpringBootTest
@ActiveProfiles("test")
class ExpenseTrackerApplicationTests {

    @Test
    void contextLoads() {
    }
}
