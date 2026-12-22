package com.example.cbredis.msaccount.cache;

import com.example.cbredis.msaccount.domain.AccountBalance;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

// TODO (Persona A): implementar el acceso real a Redis, con TTL configurable.
// Por ahora se comporta como un cache siempre vacio.
@Repository
public class AccountBalanceCacheRepository {

    public Mono<AccountBalance> findByAccountId(String accountId) {
        return Mono.empty();
    }

    public Mono<Boolean> save(AccountBalance balance) {
        return Mono.just(false);
    }

}
