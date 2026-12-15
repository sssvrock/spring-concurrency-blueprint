package com.vinodsakala.virtualthread.controller;

import com.vinodsakala.virtualthread.dto.ConcurrencyMetricsResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;

@RestController
@Profile("reactive")
@RequestMapping("/api/v1/concurrency")
public class ReactiveConcurrencyController {

    private final DatabaseClient databaseClient;

    public ReactiveConcurrencyController(DatabaseClient databaseClient) {
        this.databaseClient = databaseClient;
    }

    @GetMapping("/io-bound")
    public Mono<ConcurrencyMetricsResponse> runReactiveIo(
            @RequestParam(defaultValue = "50") long delayMs) {
        long start = System.nanoTime();

        return databaseClient.sql("SELECT 1")
                .fetch()
                .first()
                .delayElement(Duration.ofMillis(delayMs))
                .map(row -> {
                    Thread current = Thread.currentThread();
                    long elapsedMs = (System.nanoTime() - start) / 1_000_000;
                    return new ConcurrencyMetricsResponse(
                            "SPRING_WEBFLUX_R2DBC",
                            current.getName(),
                            current.isVirtual(),
                            elapsedMs,
                            "Reactive R2DBC non-blocking execution",
                            Instant.now()
                    );
                });
    }

    @GetMapping("/mobile-fanout/{userId}")
    public Mono<ConcurrencyMetricsResponse> runReactiveMobileFanOut(
            @PathVariable String userId) {
        long start = System.nanoTime();

        Mono<String> profileMono = Mono.just("Profile(" + userId + ")")
                .delayElement(Duration.ofMillis(40));
        Mono<String> feedMono = Mono.just("FeedItems(12)")
                .delayElement(Duration.ofMillis(50));

        return Mono.zip(profileMono, feedMono)
                .map(tuple -> {
                    Thread current = Thread.currentThread();
                    long elapsedMs = (System.nanoTime() - start) / 1_000_000;
                    return new ConcurrencyMetricsResponse(
                            "WEBFLUX_MONO_ZIP_FANOUT",
                            current.getName(),
                            current.isVirtual(),
                            elapsedMs,
                            tuple.getT1() + " + " + tuple.getT2(),
                            Instant.now()
                    );
                });
    }
}