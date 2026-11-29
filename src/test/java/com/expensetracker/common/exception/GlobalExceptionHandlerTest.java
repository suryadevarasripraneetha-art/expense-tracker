package com.expensetracker.common.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test: no Spring Boot context, no database. A tiny fake controller throws
 * exceptions and we check the JSON our handler turns them into.
 */
class GlobalExceptionHandlerTest {

    @RestController
    static class FakeController {
        record Payload(@NotBlank String description, @Positive BigDecimal amount) {
        }

        @GetMapping("/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Expense", 9);
        }

        @GetMapping("/business")
        void business() {
            throw new BusinessException("Email already registered");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret internal detail");
        }

        @PostMapping("/validate")
        void validate(@Valid @RequestBody Payload payload) {
        }
    }

    private final MockMvcTester mvc = MockMvcTester.of(
            java.util.List.of(new FakeController()),
            builder -> builder.setControllerAdvice(new GlobalExceptionHandler()).build());

    @Test
    void notFoundBecomes404ProblemDetail() {
        assertThat(mvc.get().uri("/not-found"))
                .hasStatus(404)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Expense with id 9 not found");
    }

    @Test
    void businessRuleBecomes400() {
        assertThat(mvc.get().uri("/business"))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Email already registered");
    }

    @Test
    void validationErrorsListEveryBadField() {
        var result = mvc.post().uri("/validate")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"description": "", "amount": -5}
                        """);
        assertThat(result).hasStatus(400);
        assertThat(result).bodyJson().extractingPath("$.errors.description").isNotNull();
        assertThat(result).bodyJson().extractingPath("$.errors.amount").isNotNull();
    }

    @Test
    void unexpectedErrorsDoNotLeakDetails() {
        assertThat(mvc.get().uri("/boom"))
                .hasStatus(500)
                .bodyText()
                .doesNotContain("secret internal detail");
    }
}
