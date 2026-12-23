package com.example.cbredis.msaccount.config;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Slf4j
@Configuration
public class RateLimiterLogConfig {

    @Bean
    public ApplicationRunner rateLimiterLogs(RateLimiterRegistry registry) {
        return args -> {
            RateLimiter limiter = registry.rateLimiter("backendService");
            limiter.getEventPublisher()
                    .onSuccess(e -> log.info("RateLimiter {}: PERMITIDO, disponibles={}",
                            e.getRateLimiterName(), limiter.getMetrics().getAvailablePermissions()))
                    .onFailure(e -> log.warn("RateLimiter {}: RECHAZADO, disponibles={}",
                            e.getRateLimiterName(), limiter.getMetrics().getAvailablePermissions()));
        };
    }
}