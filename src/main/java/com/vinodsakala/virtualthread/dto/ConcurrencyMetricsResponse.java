package com.vinodsakala.virtualthread.dto;


import java.time.Instant;

public record ConcurrencyMetricsResponse(
        String model,
        String threadName,
        boolean isVirtualThread,
        long executionTimeMs,
        String payloadSummary,
        Instant timestamp
) {}
