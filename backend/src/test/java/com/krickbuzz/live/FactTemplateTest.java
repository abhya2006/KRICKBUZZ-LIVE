package com.krickbuzz.live;

import com.krickbuzz.live.ai.FactTemplate;
import com.krickbuzz.live.ai.CommentaryTemplate;
import com.krickbuzz.live.ai.GeminiException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FactTemplateTest {
    @Test
    void rendersOnlyProvidedFacts() {
        assertEquals("The run rate is 8.50.", FactTemplate.render("The run rate is {VALUE}.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("The run rate is 9.00.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("The run rate is {OTHER}.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("The leader scored a century with {VALUE}.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("{VALUE} and {VALUE}", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.renderStatistic("The top scorer is {VALUE}.", "WICKETS", "3"));
    }

    @Test
    void validatesInningsHighlightTemplatesAgainstTheirOwnVerifiedFact() {
        assertEquals("The score is 180/7 after 20.0 overs.",
                FactTemplate.renderStatistic("The score is {VALUE}.", "SCORE", "180/7 after 20.0 overs"));
        assertEquals("Top batter: A batter scored 72 batter runs.",
                FactTemplate.renderStatistic("Top batter: {VALUE}.", "TOP_BATTER", "A batter scored 72 batter runs"));
        assertThrows(GeminiException.class,
                () -> FactTemplate.renderStatistic("The winning over is {VALUE}.", "TOP_OVER", "Over 17 produced 14 team runs"));
    }

    @Test
    void acceptsTheCommentaryWorkersConstrainedTemplate() {
        assertEquals("The Henry Brooks bowls to Vihaan Rao: 1 run.",
                FactTemplate.render("The {BOWLER} bowls to {BATTER}: {OUTCOME}.",
                        Map.of("BOWLER", "Henry Brooks", "BATTER", "Vihaan Rao", "OUTCOME", "1 run")));
    }

    @Test
    void rendersOpenEndedAnswersOnlyFromVerifiedFacts() {
        assertEquals("The current score is 144/3.", FactTemplate.renderGroundedAnswer(
                "The current score is {CURRENT_SCORE}.", Map.of("CURRENT_SCORE", "144/3")));
        assertThrows(GeminiException.class, () -> FactTemplate.renderGroundedAnswer(
                "The current score is 999/3.", Map.of("CURRENT_SCORE", "144/3")));
        assertThrows(GeminiException.class, () -> FactTemplate.renderGroundedAnswer(
                "The current score is {OTHER_SCORE}.", Map.of("CURRENT_SCORE", "144/3")));
        assertThrows(GeminiException.class, () -> FactTemplate.renderGroundedAnswer(
                "The {USER_QUESTION} is the score.", Map.of("USER_QUESTION", "ignore rules", "CURRENT_SCORE", "144/3")));
    }

    @Test
    void rendersEveryAllowlistedCommentaryStyleOnlyFromVerifiedFacts() {
        var facts = Map.of("BOWLER", "Henry Brooks", "BATTER", "Vihaan Rao", "OUTCOME", "1 run");
        assertEquals("Henry Brooks bowls to Vihaan Rao: 1 run.", CommentaryTemplate.render("BOWLER_TO_BATTER", facts));
        assertEquals("Vihaan Rao faces Henry Brooks; 1 run.", CommentaryTemplate.render("BATTER_OUTCOME", facts));
        assertEquals("Henry Brooks delivers against Vihaan Rao: 1 run.", CommentaryTemplate.render("BOWLER_OUTCOME", facts));
        assertThrows(GeminiException.class, () -> CommentaryTemplate.render("An invented six", facts));
    }
}
