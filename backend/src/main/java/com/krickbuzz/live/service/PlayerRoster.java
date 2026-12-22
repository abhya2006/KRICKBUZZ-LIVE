package com.krickbuzz.live.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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

    @Transactional
    public void configure(UUID match, List<String> homeBatting, List<String> homeBowling,
                          List<String> awayBatting, List<String> awayBowling) {
        jdbc.query("select id from matches where id = ? for update", rs -> null, match);
        replace(match, "HOME", homeBatting, homeBowling);
        replace(match, "AWAY", awayBatting, awayBowling);
    }

    private void replace(UUID match, String side, List<String> batting, List<String> bowling) {
        List<String> names = normalize(batting, "Each team needs 11 unique players.");
        List<String> bowlers = normalize(bowling, "Choose five unique bowling-order players.");
        if (names.size() != 11 || bowlers.size() != 5 || bowlers.stream().anyMatch(name ->
                names.stream().noneMatch(player -> player.equalsIgnoreCase(name))))
            throw new IllegalArgumentException("Each team needs 11 unique players and five bowlers selected from that team.");
        java.util.Map<String, Integer> bowlingOrder = new java.util.HashMap<>();
        for (int i = 0; i < bowlers.size(); i++) bowlingOrder.put(bowlers.get(i).toLowerCase(java.util.Locale.ROOT), i + 1);
        jdbc.update("delete from match_players where match_id = ? and side = ?", match, side);
        var rows = new java.util.ArrayList<Object[]>();
        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            rows.add(new Object[]{match, side, i + 1, bowlingOrder.get(name.toLowerCase(java.util.Locale.ROOT)), name});
        }
        jdbc.batchUpdate("insert into match_players(match_id,side,batting_order,bowling_order,name) values (?,?,?,?,?)", rows);
    }

    private List<String> normalize(List<String> values, String message) {
        if (values == null) throw new IllegalArgumentException(message);
        List<String> normalized = values.stream().map(value -> value == null ? "" : value.trim()).toList();
        if (normalized.stream().anyMatch(String::isBlank) || normalized.stream()
                .map(value -> value.toLowerCase(java.util.Locale.ROOT)).distinct().count() != normalized.size())
            throw new IllegalArgumentException(message);
        return normalized;
    }

    public record Player(String name, int battingOrder, Integer bowlingOrder) { }
}

