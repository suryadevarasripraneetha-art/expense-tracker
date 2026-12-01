package com.expensetracker.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits how often one client (IP address) may call the sensitive public endpoints.
 * Slows down password guessing, signup spam and mass "forgot password" emails.
 * <p>
 * Algorithm: <b>sliding window log</b>, i.e. keep the times of the last requests per
 * (rule, IP); if there are already "limit" requests inside the window, answer
 * 429 Too Many Requests with a Retry-After header.
 * <p>
 * In-memory = per app instance. With several instances you'd use a shared store
 * (Redis, e.g. with Bucket4j) or the API gateway / reverse proxy.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10) // before Spring Security: cheap rejection first
public class RateLimitFilter extends OncePerRequestFilter {

    record Rule(String path, int limit, Duration window) {
    }

    static final Map<String, Rule> RULES = Map.of(
            "/api/auth/login", new Rule("/api/auth/login", 10, Duration.ofMinutes(1)),
            "/api/auth/signup", new Rule("/api/auth/signup", 5, Duration.ofMinutes(10)),
            "/api/auth/forgot-password", new Rule("/api/auth/forgot-password", 5, Duration.ofMinutes(15)),
            "/api/auth/reset-password", new Rule("/api/auth/reset-password", 10, Duration.ofMinutes(15)),
            "/api/auth/verify-email", new Rule("/api/auth/verify-email", 10, Duration.ofMinutes(15)));

    private final boolean enabled;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public RateLimitFilter(@Value("${app.rate-limit.enabled:true}") boolean enabled) {
        this.enabled = enabled;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled || !"POST".equals(request.getMethod()) || !RULES.containsKey(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Rule rule = RULES.get(request.getRequestURI());
        long retryAfterSeconds = tryAcquire(rule, request.getRemoteAddr(), System.currentTimeMillis());
        if (retryAfterSeconds > 0) {
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
            ProblemJsonWriter.write(request, response, HttpStatus.TOO_MANY_REQUESTS,
                    "Too many attempts. Please wait " + retryAfterSeconds + " seconds and try again.");
            return;
        }
        chain.doFilter(request, response);
    }

    /** Returns 0 if allowed (and records the hit), otherwise the seconds until a slot frees up. */
    long tryAcquire(Rule rule, String clientIp, long nowMillis) {
        Deque<Long> times = hits.computeIfAbsent(rule.path() + "|" + clientIp, k -> new ArrayDeque<>());
        synchronized (times) {
            long windowStart = nowMillis - rule.window().toMillis();
            while (!times.isEmpty() && times.peekFirst() <= windowStart) {
                times.pollFirst();                    // forget requests that left the window
            }
            if (times.size() >= rule.limit()) {
                long oldest = times.peekFirst();
                return Math.max(1, (oldest + rule.window().toMillis() - nowMillis + 999) / 1000);
            }
            times.addLast(nowMillis);
            return 0;
        }
    }

    /** Every 10 minutes: drop entries with no recent requests, so the map can't grow forever. */
    @Scheduled(fixedDelay = 600_000)
    void cleanUp() {
        long now = System.currentTimeMillis();
        hits.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                Long last = entry.getValue().peekLast();
                return last == null || now - last > Duration.ofMinutes(15).toMillis();
            }
        });
    }
}
