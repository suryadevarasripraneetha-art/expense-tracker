package com.expensetracker.common.aop;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * AOP example: logs the duration of every method marked {@link LogExecutionTime}.
 * <p>
 * Spring wraps the target bean in a proxy; calls go through {@link #logTime}
 * first, which calls {@code joinPoint.proceed()} to run the real method.
 * Note: a method calling another method on the same object ("self-invocation")
 * bypasses the proxy, so the aspect does not run for that inner call.
 */
@Slf4j
@Aspect
@Component
public class ExecutionTimeAspect {

    @Around("@annotation(com.expensetracker.common.aop.LogExecutionTime) "
            + "|| @within(com.expensetracker.common.aop.LogExecutionTime)")
    public Object logTime(ProceedingJoinPoint joinPoint) throws Throwable {
        long start = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            long ms = (System.nanoTime() - start) / 1_000_000;
            log.debug("{} took {} ms", joinPoint.getSignature().toShortString(), ms);
        }
    }
}
