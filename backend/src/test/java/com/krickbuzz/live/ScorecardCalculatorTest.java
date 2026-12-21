package com.krickbuzz.live;

import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.DismissalType;
import com.krickbuzz.live.entity.ExtraType;
import com.krickbuzz.live.service.ScorecardCalculator;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ScorecardCalculatorTest {
    @Test
    void separatesExtrasAndCountsOnlyLegalBallsForOvers() {
        Ball four = ball("Batter A", true, 4, 0, null, 4, 0, 1);
        Ball wide = ball("Batter A", false, 0, 1, ExtraType.WIDE, 5, 0, 1);
        Ball bye = ball("Batter A", true, 0, 2, ExtraType.BYE, 7, 0, 2);
        Ball wicket = ball("Batter A", true, 0, 0, null, 7, 1, 3);
        wicket.setIsWicket(true);
        wicket.setDismissalType(DismissalType.CAUGHT);
        var card = ScorecardCalculator.calculate(1, 4, List.of(four, wide, bye, wicket)).innings().getFirst();
        assertEquals("0.3", card.overs());
        assertEquals(14.0, card.runRate());
        assertEquals(1, card.extras().get("WIDE"));
        assertEquals(2, card.extras().get("BYE"));
        assertEquals(4, card.batters().getFirst().runs());
        assertEquals(3, card.batters().getFirst().balls());
        assertEquals("CAUGHT", card.batters().getFirst().dismissal());
        assertEquals(5, card.bowlers().getFirst().runs());
        assertEquals(1, card.bowlers().getFirst().wickets());
        assertEquals(7, card.overSummary().getFirst().runs());
        assertEquals(3, card.overSummary().getFirst().legalBalls());
        assertEquals(1, card.overSummary().getFirst().wickets());
        assertEquals(4, card.runMix().fours());
        assertEquals(3, card.runMix().extras());
    }

    private Ball ball(String batter, boolean legal, int runs, int extras, ExtraType type, int total, int wickets, int legalBalls) {
        Ball b = new Ball();
        b.setCycleNumber(1); b.setInnings(1); b.setOverNumber(1); b.setBatsmanName(batter); b.setBowlerName("Bowler");
        b.setLegal(legal); b.setRuns(runs); b.setExtras(extras); b.setExtraType(type);
        b.setInningsRuns(total); b.setInningsWickets(wickets); b.setLegalBalls(legalBalls);
        return b;
    }
}
