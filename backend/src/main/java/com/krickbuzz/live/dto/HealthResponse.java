package com.krickbuzz.live.dto;

/**
 * Response body for GET /api/health.
 * Serializes to exactly: {"status":"ok"}
 */
public record HealthResponse(String status) {

    public static HealthResponse ok() {
        return new HealthResponse("ok");
    }
}
