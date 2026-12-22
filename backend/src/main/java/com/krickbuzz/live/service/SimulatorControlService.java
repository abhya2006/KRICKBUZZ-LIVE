package com.krickbuzz.live.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class SimulatorControlService {
    private final JdbcTemplate jdbc;

    public SimulatorControlService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public boolean isAutomaticEnabled(UUID matchId) {
        Boolean enabled = jdbc.query("select automatic_enabled from match_simulator_control where match_id = ?",
                rs -> rs.next() ? rs.getBoolean(1) : null, matchId);
        return Boolean.TRUE.equals(enabled);
    }

    @Transactional
    public boolean setAutomaticEnabled(UUID matchId, boolean enabled) {
        jdbc.query("select id from matches where id = ? for update", rs -> null, matchId);
        return jdbc.update("update match_simulator_control set automatic_enabled = ?, updated_at = now() where match_id = ?",
                enabled, matchId) == 1;
    }
}

