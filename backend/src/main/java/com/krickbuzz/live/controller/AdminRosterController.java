package com.krickbuzz.live.controller;

import com.krickbuzz.live.service.DeliveryService;
import com.krickbuzz.live.service.PlayerRoster;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
public class AdminRosterController {
    private final DeliveryService matches;
    private final PlayerRoster roster;

    public AdminRosterController(DeliveryService matches, PlayerRoster roster) {
        this.matches = matches;
        this.roster = roster;
    }

    @GetMapping("/api/admin/matches/{id}/roster")
    public Roster get(@PathVariable String id) {
        var match = demo(id);
        return new Roster(names(match.id(), "HOME"), bowling(match.id(), "HOME"),
                names(match.id(), "AWAY"), bowling(match.id(), "AWAY"));
    }

    @PutMapping("/api/admin/matches/{id}/roster")
    public Roster put(@PathVariable String id, @Valid @RequestBody RosterRequest request) {
        var match = demo(id);
        try {
            roster.configure(match.id(), request.homeBatting(), request.homeBowling(), request.awayBatting(), request.awayBowling());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, ex.getMessage());
        }
        return get(id);
    }

    private DeliveryService.MatchRef demo(String id) {
        var match = matches.resolve(id);
        if (!"demo".equals(match.publicId())) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Only the demo match roster can be configured.");
        return match;
    }

    private List<String> names(java.util.UUID match, String side) {
        return roster.players(match, side).stream().map(PlayerRoster.Player::name).toList();
    }
    private List<String> bowling(java.util.UUID match, String side) {
        return roster.players(match, side).stream().filter(player -> player.bowlingOrder() != null)
                .sorted(java.util.Comparator.comparingInt(PlayerRoster.Player::bowlingOrder)).map(PlayerRoster.Player::name).toList();
    }

    public record RosterRequest(@NotNull @Size(min = 11, max = 11) List<@NotEmpty @Size(max = 100) String> homeBatting,
                                @NotNull @Size(min = 5, max = 5) List<@NotEmpty @Size(max = 100) String> homeBowling,
                                @NotNull @Size(min = 11, max = 11) List<@NotEmpty @Size(max = 100) String> awayBatting,
                                @NotNull @Size(min = 5, max = 5) List<@NotEmpty @Size(max = 100) String> awayBowling) { }
    public record Roster(List<String> homeBatting, List<String> homeBowling, List<String> awayBatting, List<String> awayBowling) { }
}

