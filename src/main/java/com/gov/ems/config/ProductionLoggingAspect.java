package com.gov.ems.config;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

/**
 * DEBUG-level execution tracing for application controllers/services.
 * Production INFO logs remain useful and compact; DEBUG can be enabled when
 * diagnosing a difficult issue without changing application code.
 */
@Aspect
@Component
@Slf4j
public class ProductionLoggingAspect {

    @Around("execution(* com.gov.ems.controller..*(..)) || execution(* com.gov.ems.service..*(..))")
    public Object trace(ProceedingJoinPoint pjp) throws Throwable {
        long started = System.nanoTime();
        String signature = pjp.getSignature().toShortString();
        log.debug("APP_METHOD_START method={}", signature);
        try {
            Object result = pjp.proceed();
            log.debug("APP_METHOD_END method={} durationMs={}", signature, elapsedMs(started));
            return result;
        } catch (Throwable ex) {
            log.error("APP_METHOD_FAILED method={} durationMs={} exceptionType={} message={}",
                    signature, elapsedMs(started), ex.getClass().getSimpleName(), ex.getMessage(), ex);
            throw ex;
        }
    }

    private long elapsedMs(long started) {
        return (System.nanoTime() - started) / 1_000_000;
    }
}
