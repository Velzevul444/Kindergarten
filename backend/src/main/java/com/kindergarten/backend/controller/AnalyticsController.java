package com.kindergarten.backend.controller;

import com.kindergarten.backend.dto.AnalyticsResponse;
import com.kindergarten.backend.service.AnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class AnalyticsController {
    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics/summary")
    public AnalyticsResponse summary() {
        return analyticsService.getSummary();
    }
}
