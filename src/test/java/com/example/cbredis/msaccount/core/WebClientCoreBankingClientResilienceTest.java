package com.example.cbredis.msaccount.core;

import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Valida los flujos 2 (circuit breaker + retry) y 3 (rate limiter) del Taller 5.
 * El API Core Banking se simula con un HttpServer embebido del JDK.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class WebClientCoreBankingClientResilienceTest {

    private static final AtomicInteger hits = new AtomicInteger();
    private static volatile int responseStatus = 500;
    private static final HttpServer coreBankingMock = startMock();

    @Autowired
    private WebTestClient webTestClient;

    @Autowired
    private CircuitBreakerRegistry circuitBreakerRegistry;

    @Autowired
    private RetryRegistry retryRegistry;

    @DynamicPropertySource
    static void coreBankingUrl(DynamicPropertyRegistry registry) {
        registry.add("core-banking.base-url",
                () -> "http://localhost:" + coreBankingMock.getAddress().getPort());
        // reintentos rapidos para que el test no tarde
        registry.add("resilience4j.retry.instances.coreBankingRetry.waitDuration", () -> "10ms");
    }

    private static HttpServer startMock() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
            server.createContext("/accounts/core", exchange -> {
                hits.incrementAndGet();
                String accountId = exchange.getRequestURI().getPath().split("/")[3];
                byte[] body = (responseStatus == 200
                        ? "{\"accountId\":\"" + accountId + "\",\"balance\":1500.00,"
                          + "\"currency\":\"PEN\",\"accountType\":\"PREMIUM\"}"
                        : "{\"error\":\"internal\"}").getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(responseStatus, body.length);
                try (OutputStream os = exchange.getResponseBody()) {
                    os.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @AfterAll
    static void stopMock() {
        coreBankingMock.stop(0);
    }

    @BeforeEach
    void reset() {
        hits.set(0);
        responseStatus = 500;
        circuitBreakerRegistry.circuitBreaker("coreBankingClient").reset();
    }

    @Test
    void cbRetry_cuandoCoreRespondeError500_reintentaTresVecesYDevuelveFallback() {
        webTestClient.get().uri("/accounts/cbretry/{id}/balance", "123")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.accountId").isEqualTo("123")
                .jsonPath("$.currency").isEqualTo("ERROR")
                .jsonPath("$.accountType").isEqualTo("ERROR");

        int maxAttempts = retryRegistry.retry("coreBankingRetry").getRetryConfig().getMaxAttempts();
        assertThat(maxAttempts).isEqualTo(3);
        assertThat(hits.get()).isEqualTo(maxAttempts);
    }

    @Test
    void cbRetry_trasVariosFallos_abreCircuitoYNoLlamaAlCore() {
        CircuitBreaker cb = circuitBreakerRegistry.circuitBreaker("coreBankingClient");

        // 2 peticiones x 3 intentos: al 5.º fallo (minimumNumberOfCalls) con 100% > 50% el CB se abre
        for (int i = 0; i < 2; i++) {
            webTestClient.get().uri("/accounts/cbretry/{id}/balance", "123")
                    .exchange().expectStatus().isOk();
        }
        assertThat(cb.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        hits.set(0);
        webTestClient.get().uri("/accounts/cbretry/{id}/balance", "123")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.currency").isEqualTo("ERROR")
                .jsonPath("$.accountType").isEqualTo("ERROR");
        assertThat(hits.get()).isZero(); // circuito abierto: fallback inmediato
    }

    @Test
    void cbRetry_cuandoCoreRespondeOk_devuelveSaldoSinReintentos() {
        responseStatus = 200;

        webTestClient.get().uri("/accounts/cbretry/{id}/balance", "123")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.currency").isEqualTo("PEN")
                .jsonPath("$.accountType").isEqualTo("PREMIUM");

        assertThat(hits.get()).isEqualTo(1);
    }

    @Test
    void rateLimiter_superadoElLimiteDelPeriodo_devuelveFallback() {
        responseStatus = 200;

        // limit-for-period: 2 -> las dos primeras pasan
        for (int i = 0; i < 2; i++) {
            webTestClient.get().uri("/accounts/rl/{id}/balance", "123")
                    .exchange()
                    .expectStatus().isOk()
                    .expectBody().jsonPath("$.currency").isEqualTo("PEN");
        }

        // la tercera espera timeout-duration (2s) y cae en el fallback
        webTestClient.get().uri("/accounts/rl/{id}/balance", "123")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.currency").isEqualTo("ERROR RATELIMITER")
                .jsonPath("$.accountType").isEqualTo("ERROR RATELIMITER");

        assertThat(hits.get()).isEqualTo(2);
    }
}
