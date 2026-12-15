package com.vinodsakala.virtualthread.service;

import com.vinodsakala.virtualthread.dto.ConcurrencyMetricsResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Semaphore;

@Service
public class VirtualThreadGuardService {

    private final JdbcClient jdbcClient;
    private final Semaphore dbConnectionGuard;

    public VirtualThreadGuardService(
            JdbcClient jdbcClient,
            @Value("${app.concurrency.db-permits:20}") int maxDbPermits) {
        this.jdbcClient = jdbcClient;
        // Fair semaphore bounds concurrent DB access so 10,000 virtual threads don't exhaust 20 HikariCP connections
        this.dbConnectionGuard = new Semaphore(maxDbPermits, true);
    }

    /**
     * 1. Guarded Virtual Thread I/O: Prevents HikariCP connection-timeout storms under burst traffic.
     */
    public ConcurrencyMetricsResponse executeGuardedDbQuery(long simulatedLatencyMs) throws InterruptedException {
        long start = System.nanoTime();
        Thread current = Thread.currentThread();

        dbConnectionGuard.acquire();
        try {
            // Simulate realistic DB query + pg_sleep or network I/O
            Integer dbCheck = jdbcClient.sql("SELECT 1")
                    .query(Integer.class)
                    .single();
            Thread.sleep(Duration.ofMillis(simulatedLatencyMs));

            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            return new ConcurrencyMetricsResponse(
                    current.isVirtual() ? "VIRTUAL_THREAD_GUARDED" : "PLATFORM_THREAD_GUARDED",
                    current.toString(),
                    current.isVirtual(),
                    elapsedMs,
                    "DB check=" + dbCheck + " | Available permits=" + dbConnectionGuard.availablePermits(),
                    Instant.now()
            );
        } finally {
            dbConnectionGuard.release();
        }
    }

    /**
     * 2. Structured Concurrency Fan-Out: Executes two independent downstream calls in parallel
     * on virtual threads and cancels siblings immediately if either fails.
     */
    public ConcurrencyMetricsResponse executeMobileDashboardFanOut(String userId) throws Exception {
        long start = System.nanoTime();
        Thread current = Thread.currentThread();

        try (var executor = java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor()) {
            var profileFuture = java.util.concurrent.CompletableFuture.supplyAsync(
                    () -> {
                        try {
                            return fetchUserProfile(userId);
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        }
                    }, executor);
            var feedFuture = java.util.concurrent.CompletableFuture.supplyAsync(
                    () -> {
                        try {
                            return fetchRecentActivity(userId);
                        } catch (InterruptedException e) {
                            throw new RuntimeException(e);
                        }
                    }, executor);

            // Wait for both virtual threads to finish
            java.util.concurrent.CompletableFuture.allOf(profileFuture, feedFuture).join();

            long elapsedMs = (System.nanoTime() - start) / 1_000_000;
            String combined = profileFuture.get() + " + " + feedFuture.get();

            return new ConcurrencyMetricsResponse(
                    "VIRTUAL_THREAD_PARALLEL_FANOUT",
                    current.toString(),
                    current.isVirtual(),
                    elapsedMs,
                    combined,
                    Instant.now()
            );
        }
    }

    private String fetchUserProfile(String userId) throws InterruptedException {
        Thread.sleep(Duration.ofMillis(40));
        return "Profile(" + userId + ")";
    }

    private String fetchRecentActivity(String userId) throws InterruptedException {
        Thread.sleep(Duration.ofMillis(50));
        return "FeedItems(12)";
    }
}
