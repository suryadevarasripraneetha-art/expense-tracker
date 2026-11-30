package com.expensetracker.common.web;

import com.expensetracker.common.aop.LogExecutionTime;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** A public endpoint to check the API is up, without logging in. */
@Tag(name = "Public", description = "Endpoints that need no login")
@RestController
@RequestMapping("/api/public")
public class PublicInfoController {

    private final String appName;

    public PublicInfoController(@Value("${spring.application.name}") String appName) {
        this.appName = appName;
    }

    /** A Java record: an immutable data class with constructor, getters, equals/hashCode and toString. */
    public record InfoResponse(String app, String status, Instant serverTime) {
    }

    @LogExecutionTime
    @Operation(summary = "API status", description = "Returns app name and server time.")
    @GetMapping("/info")
    public InfoResponse info() {
        return new InfoResponse(appName, "UP", Instant.now());
    }
}
