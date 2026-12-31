package com.campusconnect.controller;

import java.util.Map;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("hosted")
public class HealthController {
    private final ApplicationAvailability availability;
    private final JdbcTemplate database;

    public HealthController(ApplicationAvailability availability, JdbcTemplate database) {
        this.availability = availability;
        this.database = database;
    }

    @GetMapping("/healthz")
    ResponseEntity<Map<String, String>> readiness() {
        if (availability.getReadinessState() != ReadinessState.ACCEPTING_TRAFFIC) return unavailable();
        try {
            database.queryForObject("SELECT 1", Integer.class);
            return ResponseEntity.ok(Map.of("status", "up"));
        } catch (DataAccessException exception) {
            return unavailable();
        }
    }

    private ResponseEntity<Map<String, String>> unavailable() {
        return ResponseEntity.status(503).body(Map.of("status", "unavailable"));
    }
}
