package com.vinodsakala.virtualthread.controller;

import com.vinodsakala.virtualthread.dto.ConcurrencyMetricsResponse;
import com.vinodsakala.virtualthread.service.VirtualThreadGuardService;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile({"platform", "virtual"})
@RequestMapping("/api/v1/concurrency")
public class ServletConcurrencyController {

    private final VirtualThreadGuardService service;

    public ServletConcurrencyController(VirtualThreadGuardService service) {
        this.service = service;
    }

    @GetMapping("/io-bound")
    public ConcurrencyMetricsResponse runGuardedIo(
            @RequestParam(defaultValue = "50") long delayMs) throws InterruptedException {
        return service.executeGuardedDbQuery(delayMs);
    }

    @GetMapping("/mobile-fanout/{userId}")
    public ConcurrencyMetricsResponse runMobileFanOut(
            @PathVariable String userId) throws Exception {
        return service.executeMobileDashboardFanOut(userId);
    }
}
