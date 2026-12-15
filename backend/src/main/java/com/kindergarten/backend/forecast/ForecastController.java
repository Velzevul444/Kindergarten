package com.kindergarten.backend.forecast;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/workspace/analytics")
public class ForecastController {
    private final ForecastService service;
    public ForecastController(ForecastService service) { this.service=service; }
    @GetMapping public ForecastService.Summary summary() { return service.summary(); }
    @PostMapping("/train") public ForecastService.Summary train() { return service.train(); }
}
