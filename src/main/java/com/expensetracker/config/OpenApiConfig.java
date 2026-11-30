package com.expensetracker.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI: http://localhost:8080/swagger-ui.html
 * <p>
 * The "bearerAuth" scheme adds an "Authorize" button where you paste a JWT
 * access token (used from phase 2 onwards).
 */
@Configuration
@OpenAPIDefinition(info = @Info(
        title = "Expense Tracker API",
        version = "v1",
        description = "Personal finance API: income, expenses, budgets, savings and analysis."))
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT")
public class OpenApiConfig {
}
