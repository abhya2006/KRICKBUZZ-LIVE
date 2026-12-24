package com.krickbuzz.live.ai;

import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class CommentaryWorker {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommentaryWorker.class);
    private static final int BATCH_SIZE = 10;
    private final CommentaryStore store;
    private final GeminiClient gemini;
    private final ExecutorService workers = Executors.newSingleThreadExecutor();
    private final AtomicBoolean busy = new AtomicBoolean();
    private final AtomicBoolean prioritizeNewest = new AtomicBoolean(true);
    private final AtomicBoolean missingProviderLogged = new AtomicBoolean();
    private final AtomicBoolean fallbackModeLogged = new AtomicBoolean();

    public CommentaryWorker(CommentaryStore store, GeminiClient gemini) { this.store = store; this.gemini = gemini; }

    // Keep the newest delivery close to live. The work stays on this bounded
    // background executor, so provider latency never blocks score persistence or WS fanout.
    @Scheduled(fixedDelayString = "${app.ai.commentary-batch-delay:1000}")
    public void tick() {
        if (!busy.compareAndSet(false, true)) return;
        boolean newest = prioritizeNewest.getAndSet(!prioritizeNewest.get());
        workers.submit(() -> processBatch(newest));
    }

    private void processBatch(boolean newest) {
        List<CommentaryStore.Job> jobs = List.of();
        try {
            jobs = store.claimBatch(newest, BATCH_SIZE);
            if (jobs.isEmpty()) return;
            if (!gemini.configured() || gemini.rateLimited()) {
                boolean configured = gemini.configured();
                AtomicBoolean logged = configured ? fallbackModeLogged : missingProviderLogged;
                if (logged.compareAndSet(false, true)) {
                    log.warn(configured
                            ? "AI provider is rate-limited; persisting verified-data commentary until it recovers"
                            : "No AI provider is configured; persisting verified-data commentary until one is available");
                }
                persistFallback(jobs);
                return;
            }
            missingProviderLogged.set(false);
            fallbackModeLogged.set(false);
            Map<String, String> verifiedFacts = new LinkedHashMap<>();
            Set<String> outputFields = new LinkedHashSet<>();
            for (int i = 0; i < jobs.size(); i++) {
                int number = i + 1;
                CommentaryStore.Job job = jobs.get(i);
                job.facts().forEach((key, value) -> verifiedFacts.put("BALL_" + number + "_" + key, value));
                outputFields.add("STYLE_" + number);
            }
            var styles = gemini.templates("For every numbered ball, choose one concise cricket commentary " +
                    "STYLE based only on that ball's verified facts. Each STYLE must be exactly one of " +
                    "BOWLER_TO_BATTER, BATTER_OUTCOME, or BOWLER_OUTCOME. Return no prose, names, numbers, " +
                    "or punctuation in any STYLE field.", verifiedFacts, outputFields);
            for (int i = 0; i < jobs.size(); i++) {
                var job = jobs.get(i);
                try {
                    store.complete(job, CommentaryTemplate.render(styles.get("STYLE_" + (i + 1)), job.facts()));
                } catch (RuntimeException ex) {
                    log.warn("Commentary generation failed for ball {}: {}", job.ballId(), ex.getMessage());
                    store.failed(job);
                }
            }
        } catch (GeminiException ex) {
            if (ex.rateLimited()) {
                if (fallbackModeLogged.compareAndSet(false, true))
                    log.warn("AI provider is rate-limited; persisting verified-data commentary until it recovers");
                persistFallback(jobs);
            } else {
                log.warn("Commentary batch generation failed for {} balls: {}", jobs.size(), ex.getMessage());
                jobs.forEach(store::failed);
            }
        } catch (RuntimeException ex) {
            log.warn("Commentary batch generation failed for {} balls: {}", jobs.size(), ex.getMessage());
            jobs.forEach(store::failed);
        } finally {
            busy.set(false);
        }
    }

    private void persistFallback(List<CommentaryStore.Job> jobs) {
        jobs.forEach(job -> store.completeFallback(job, CommentaryTemplate.renderFallback(job.facts())));
    }

    @PreDestroy
    public void shutdown() { workers.shutdownNow(); }
}
