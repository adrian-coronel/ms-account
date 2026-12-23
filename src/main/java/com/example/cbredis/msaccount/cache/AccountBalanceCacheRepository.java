package com.example.cbredis.msaccount.cache;

import com.example.cbredis.msaccount.domain.AccountBalance;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Slf4j
@Repository
public class AccountBalanceCacheRepository {

    private static final String KEY_PREFIX = "account:balance:";

    private final ReactiveRedisTemplate<String, AccountBalance> redisTemplate;
    private final Duration ttl;

    public AccountBalanceCacheRepository(
            ReactiveRedisTemplate<String, AccountBalance> redisTemplate,
            @Value("${cache.account-balance.ttl}") Duration ttl) {
        this.redisTemplate = redisTemplate;
        this.ttl = ttl;
    }

    public Mono<AccountBalance> findByAccountId(String accountId) {
        return redisTemplate.opsForValue()
                .get(buildKey(accountId))
                .onErrorResume(e -> {
                    log.warn("Error al leer de Redis: {}", e.getMessage());
                    return Mono.empty();
                });
    }

    public Mono<Boolean> save(AccountBalance balance) {
        return redisTemplate.opsForValue()
                .set(buildKey(balance.accountId()), balance, ttl)
                .onErrorResume(e -> {
                    log.warn("Error al guardar en Redis: {}", e.getMessage());
                    return Mono.just(false);
                });
    }

    private String buildKey(String accountId) {
        return KEY_PREFIX + accountId;
    }
}