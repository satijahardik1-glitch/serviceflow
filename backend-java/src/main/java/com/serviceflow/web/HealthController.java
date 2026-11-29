package com.serviceflow.web;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private static final Logger log = LoggerFactory.getLogger(HealthController.class);
    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Liveness probe. */
    @GetMapping
    public Map<String, String> health() {
        return Map.of("status", "ok");
    }

    /** Readiness probe: verifies database connectivity. */
    @GetMapping("/ready")
    public Map<String, String> ready() {
        try {
            jdbc.queryForObject("select 1", Integer.class);
        } catch (Exception e) {
            log.error("Readiness check failed", e);
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Database unavailable");
        }
        return Map.of("status", "ready");
    }
}
