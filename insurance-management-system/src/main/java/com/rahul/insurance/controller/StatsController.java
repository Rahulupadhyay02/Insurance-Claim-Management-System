package com.rahul.insurance.controller;

import com.rahul.insurance.dto.CustomerStatsResponse;
import com.rahul.insurance.dto.StatsResponse;
import com.rahul.insurance.service.StatsService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
@Tag(name = "Stats", description = "Dashboard numbers")
public class StatsController {

    private final StatsService statsService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADJUSTER','ADMIN')")
    public StatsResponse staff() {
        return statsService.staffStats();
    }

    @GetMapping("/me")
    @PreAuthorize("hasRole('CUSTOMER')")
    public CustomerStatsResponse mine() {
        return statsService.myStats();
    }
}
