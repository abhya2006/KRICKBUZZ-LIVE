package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.DeliveryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@RestController
public class PlayerProfileController {
    private final JdbcTemplate jdbc;
    private final DeliveryService matches;

    public PlayerProfileController(JdbcTemplate jdbc, DeliveryService matches) {
        this.jdbc = jdbc;
        this.matches = matches;
    }

    @GetMapping("/api/matches/{id}/players/profile")
    public Profile profile(@PathVariable String id, @RequestParam @Size(max = 100) String name) {
        var match = matches.resolve(id);
        return read(match.id(), name);
    }

    @PutMapping("/api/admin/matches/{id}/player-profile")
    public Profile update(@PathVariable String id, @Valid @RequestBody ProfileUpdate request) {
        var match = matches.resolve(id);
        if (request.photoUrl() != null && !request.photoUrl().isBlank()) {
            try {
                URI uri = URI.create(request.photoUrl().trim());
                if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null)
                    throw new IllegalArgumentException();
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Player photo must use a valid HTTPS URL.");
            }
        }
        int changed = jdbc.update("""
                update match_players set photo_url=?, career_matches=?, career_runs=?, career_wickets=?, career_catches=?
                where match_id=? and lower(name)=lower(?)
                """, blankToNull(request.photoUrl()), request.careerMatches(), request.careerRuns(),
                request.careerWickets(), request.careerCatches(), match.id(), request.name().trim());
        if (changed == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player is not in this match roster.");
        return read(match.id(), request.name());
    }

    @GetMapping("/api/admin/matches/{id}/player-profile")
    public Profile adminRead(@PathVariable String id, @RequestParam @Size(max = 100) String name) {
        var match = matches.resolve(id);
        return read(match.id(), name);
    }

    private Profile read(java.util.UUID match, String name) {
        var rows = jdbc.query("""
                select p.name, p.side, p.photo_url, p.career_matches, p.career_runs, p.career_wickets, p.career_catches,
                  coalesce((select sum(b.runs) from balls b where b.match_id=p.match_id and b.batsman_name=p.name
                    and b.cycle_number=(select max(cycle_number) from balls where match_id=p.match_id)),0) current_runs,
                  coalesce((select count(*) from balls b where b.match_id=p.match_id and b.batsman_name=p.name and b.legal=true
                    and b.cycle_number=(select max(cycle_number) from balls where match_id=p.match_id)),0) current_balls,
                  coalesce((select count(*) from balls b where b.match_id=p.match_id and b.bowler_name=p.name and b.is_wicket=true
                    and b.dismissal_type not in ('RUN_OUT','RETIRED_HURT')
                    and b.cycle_number=(select max(cycle_number) from balls where match_id=p.match_id)),0) current_bowler_wickets,
                  coalesce((select sum(b.runs + case when b.extra_type in ('WIDE','NO_BALL') then b.extras else 0 end) from balls b where b.match_id=p.match_id and b.bowler_name=p.name
                    and b.cycle_number=(select max(cycle_number) from balls where match_id=p.match_id)),0) current_bowler_runs,
                  coalesce((select count(*) from balls b where b.match_id=p.match_id and b.fielder_name=p.name
                    and b.cycle_number=(select max(cycle_number) from balls where match_id=p.match_id)),0) current_catches
                from match_players p where p.match_id=? and lower(p.name)=lower(?)
                """, (rs, i) -> new Profile(rs.getString("name"), rs.getString("side"), rs.getString("photo_url"),
                (Integer) rs.getObject("career_matches"), (Integer) rs.getObject("career_runs"),
                (Integer) rs.getObject("career_wickets"), (Integer) rs.getObject("career_catches"),
                rs.getInt("current_runs"), rs.getInt("current_balls"), rs.getInt("current_bowler_wickets"),
                rs.getInt("current_bowler_runs"), rs.getInt("current_catches")), match, name.trim());
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Player is not in this match roster.");
        return rows.getFirst();
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public record ProfileUpdate(@NotBlank @Size(max = 100) String name, @Size(max = 500) String photoUrl,
                                @Min(0) Integer careerMatches, @Min(0) Integer careerRuns,
                                @Min(0) Integer careerWickets, @Min(0) Integer careerCatches) { }
    public record Profile(String name, String side, String photoUrl, Integer careerMatches, Integer careerRuns,
                          Integer careerWickets, Integer careerCatches, int currentRuns, int currentBalls,
                          int currentBowlingWickets, int currentBowlingRuns, int currentCatches) { }
}
