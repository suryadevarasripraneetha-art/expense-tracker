package com.expensetracker.security;

import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Controller parameter shortcut: {@code @CurrentUserId Long userId} gives the
 * logged-in user's id, read from the verified JWT's "sub" claim.
 * <p>
 * It's a <b>meta-annotation</b>: Spring Security sees the {@code @AuthenticationPrincipal}
 * on it and evaluates the SpEL expression against the principal (the Jwt).
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@AuthenticationPrincipal(expression = "T(java.lang.Long).valueOf(subject)")
public @interface CurrentUserId {
}
