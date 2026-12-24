package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.HealthResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Liveness probe used by the frontend to show backend connection status.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public HealthResponse health(HttpServletResponse response) {
        // Lets read-only latency probes correct for client/server clock skew.
        response.setHeader("X-Server-Time-Millis", Long.toString(System.currentTimeMillis()));
        return HealthResponse.ok();
    }
}
