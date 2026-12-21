package com.krickbuzz.live.engine;

import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.ExtraType;
import com.krickbuzz.live.service.PlayerRoster.Player;

import java.util.List;

/** Selects the pair facing the next delivery from the recorded previous ball. */
public final class PlayerRotation {
    private PlayerRotation() { }
    public record Pair(String striker, String nonStriker) { }

    public static Pair next(Ball previous, ScoreState before, List<Player> squad) {
        if (squad.size() < 11) throw new IllegalStateException("A batting squad needs 11 players");
        if (previous == null || previous.getCycleNumber() != before.cycle() || previous.getInnings() != before.innings())
            return new Pair(squad.get(0).name(), squad.get(1).name());
        // Existing demo history predates non-striker tracking. Start from the next available pair.
        if (previous.getNonStrikerName() == null) {
            int index = Math.min(before.wickets(), 9);
            return new Pair(squad.get(index).name(), squad.get(index + 1).name());
        }
        String striker = previous.getBatsmanName();
        String other = previous.getNonStrikerName();
        if (previous.getIsWicket()) {
            int index = Math.min(previous.getInningsWickets() + 1, 10);
            striker = squad.get(index).name();
        } else {
            int running = previous.getRuns();
            if (previous.getExtraType() == ExtraType.BYE || previous.getExtraType() == ExtraType.LEG_BYE) running += previous.getExtras();
            if (previous.getExtraType() == ExtraType.WIDE || previous.getExtraType() == ExtraType.NO_BALL) running += Math.max(0, previous.getExtras() - 1);
            if (running % 2 == 1) { String swap = striker; striker = other; other = swap; }
        }
        if (previous.getLegal() && previous.getLegalBalls() % 6 == 0) {
            String swap = striker; striker = other; other = swap;
        }
        return new Pair(striker, other);
    }

    public static String bowler(int over, List<Player> squad) {
        int order = (over - 1) % 5 + 1;
        return squad.stream().filter(p -> p.bowlingOrder() != null && p.bowlingOrder() == order)
                .findFirst().orElseThrow(() -> new IllegalStateException("Missing bowling order " + order)).name();
    }
}
