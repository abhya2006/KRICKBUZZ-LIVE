package com.krickbuzz.live.ai;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CommentaryWorkerTest {
    @Test
    void generatesAndPersistsSeparateLinesForBatchInOneModelRequest() {
        CommentaryStore store = mock(CommentaryStore.class);
        GeminiClient gemini = mock(GeminiClient.class);
        var first = job("Bowler A", "Batter A", "a dot ball");
        var second = job("Bowler B", "Batter B", "four runs");
        when(gemini.configured()).thenReturn(true);
        when(store.claimBatch(true, 10)).thenReturn(List.of(first, second));
        when(gemini.templates(anyString(), anyMap(), anySet())).thenReturn(Map.of(
                "STYLE_1", "BATTER_OUTCOME", "STYLE_2", "BOWLER_OUTCOME"));

        var worker = new CommentaryWorker(store, gemini);
        try {
            worker.tick();
            verify(store, timeout(2_000)).complete(first, "Batter A faces Bowler A; a dot ball.");
            verify(store, timeout(2_000)).complete(second, "Bowler B delivers against Batter B: four runs.");
            @SuppressWarnings("unchecked") ArgumentCaptor<Map<String, String>> facts = ArgumentCaptor.forClass(Map.class);
            verify(gemini, times(1)).templates(anyString(), facts.capture(), eq(Set.of("STYLE_1", "STYLE_2")));
            assertEquals(6, facts.getValue().size());
            assertEquals("a dot ball", facts.getValue().get("BALL_1_OUTCOME"));
            assertEquals("four runs", facts.getValue().get("BALL_2_OUTCOME"));
        } finally {
            worker.shutdown();
        }
    }

    @Test
    void persistsVerifiedScoreBasedCommentaryWhenProviderIsRateLimited() {
        CommentaryStore store = mock(CommentaryStore.class);
        GeminiClient gemini = mock(GeminiClient.class);
        var first = job("Bowler A", "Batter A", "a dot ball");
        when(gemini.configured()).thenReturn(true);
        when(store.claimBatch(true, 10)).thenReturn(List.of(first));
        when(gemini.templates(anyString(), anyMap(), anySet()))
                .thenThrow(new GeminiException(true, "groq returned HTTP 429", true));

        var worker = new CommentaryWorker(store, gemini);
        try {
            worker.tick();
            verify(store, timeout(2_000)).completeFallback(first,
                    "Bowler A to Batter A: a dot ball.");
            verify(store, never()).failed(any());
        } finally {
            worker.shutdown();
        }
    }

    @Test
    void drainsCommentaryJobsWithVerifiedFallbackWhenNoProviderKeyIsConfigured() {
        CommentaryStore store = mock(CommentaryStore.class);
        GeminiClient gemini = mock(GeminiClient.class);
        var first = job("Bowler A", "Batter A", "a dot ball");
        when(gemini.configured()).thenReturn(false);
        when(store.claimBatch(true, 10)).thenReturn(List.of(first));

        var worker = new CommentaryWorker(store, gemini);
        try {
            worker.tick();
            verify(store, timeout(2_000)).completeFallback(first,
                    "Bowler A to Batter A: a dot ball.");
            verify(gemini, never()).templates(anyString(), anyMap(), anySet());
            verify(store, never()).failed(any());
        } finally {
            worker.shutdown();
        }
    }

    private CommentaryStore.Job job(String bowler, String batter, String outcome) {
        return new CommentaryStore.Job(UUID.randomUUID(), UUID.randomUUID(),
                Map.of("BOWLER", bowler, "BATTER", batter, "OUTCOME", outcome));
    }
}
