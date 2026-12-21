package com.krickbuzz.live.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

@Service
public class PlayerRoster {
    private final JdbcTemplate jdbc;
    public PlayerRoster(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Player> players(UUID match, String side) {
        return jdbc.query("""
                select name, batting_order, bowling_order from match_players
                where match_id = ? and side = ? order by batting_order
                """, (rs, row) -> new Player(rs.getString("name"), rs.getInt("batting_order"),
                rs.getObject("bowling_order", Integer.class)), match, side);
    }

    public record Player(String name, int battingOrder, Integer bowlingOrder) { }
}
