package com.krickbuzz.live;

import com.krickbuzz.live.engine.PlayerRotation;
import com.krickbuzz.live.engine.ScoreState;
import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.entity.ExtraType;
import com.krickbuzz.live.service.PlayerRoster.Player;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class PlayerRotationTest {
    private final List<Player> squad = IntStream.rangeClosed(1, 11)
            .mapToObj(n -> new Player("Player " + n, n, n <= 5 ? n : null)).toList();

    @Test void rotatesOnSinglesAndAtTheEndOfAnOver() {
        Ball ball = previous();
        ball.setRuns(1);
        assertEquals(new PlayerRotation.Pair("Player 2", "Player 1"),
                PlayerRotation.next(ball, new ScoreState(1, 1, 1, 0, 1, null), squad));
        ball.setLegalBalls(6);
        assertEquals(new PlayerRotation.Pair("Player 1", "Player 2"),
                PlayerRotation.next(ball, new ScoreState(1, 1, 1, 0, 6, null), squad));
    }

    @Test void replacesDismissedStrikerAndDoesNotRotateForAWidePenalty() {
        Ball ball = previous();
        ball.setIsWicket(true); ball.setInningsWickets(1);
        assertEquals(new PlayerRotation.Pair("Player 3", "Player 2"),
                PlayerRotation.next(ball, new ScoreState(1, 1, 0, 1, 1, null), squad));
        ball.setIsWicket(false); ball.setLegal(false); ball.setExtraType(ExtraType.WIDE); ball.setExtras(1);
        assertEquals(new PlayerRotation.Pair("Player 1", "Player 2"),
                PlayerRotation.next(ball, new ScoreState(1, 1, 1, 0, 1, null), squad));
    }

    @Test void startsANewInningsAndSelectsBowlerByOver() {
        assertEquals(new PlayerRotation.Pair("Player 1", "Player 2"),
                PlayerRotation.next(previous(), new ScoreState(1, 2, 0, 0, 0, 100), squad));
        assertEquals("Player 2", PlayerRotation.bowler(2, squad));
        assertEquals("Player 1", PlayerRotation.bowler(6, squad));
    }

    private Ball previous() {
        Ball b = new Ball();
        b.setCycleNumber(1); b.setInnings(1); b.setBatsmanName("Player 1"); b.setNonStrikerName("Player 2");
        b.setLegal(true); b.setLegalBalls(1); b.setInningsWickets(0); b.setRuns(0); b.setExtras(0); b.setIsWicket(false);
        return b;
    }
}
