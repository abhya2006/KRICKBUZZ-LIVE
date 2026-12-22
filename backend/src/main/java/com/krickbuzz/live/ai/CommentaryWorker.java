package com.krickbuzz.live.ai;

import jakarta.annotation.PreDestroy;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

@Component
public class CommentaryWorker {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommentaryWorker.class);
    private final CommentaryStore store;
    private final GeminiClient gemini;
    private final ExecutorService workers = Executors.newFixedThreadPool(2);
    private final Semaphore slots = new Semaphore(2);

    public CommentaryWorker(CommentaryStore store, GeminiClient gemini) { this.store = store; this.gemini = gemini; }

    @Scheduled(fixedDelay = 1000)
    public void tick() {
        if (!gemini.configured()) return;
        for (int i = 0; i < 2 && slots.tryAcquire(); i++) {
            // Lane zero prioritizes new deliveries; lane one advances old replay jobs.
            boolean prioritizeNewest = i == 0;
            workers.submit(() -> {
                try {
                    var job = store.claim(prioritizeNewest);
                    if (job == null) return;
                    try {
                        var template = gemini.templates("Write one concise cricket commentary line. Return LINE using each " +
                                "placeholder {BOWLER}, {BATTER}, {OUTCOME} exactly once. The only prose words allowed are " +
                                "the, a, is, are, has, have, to, for, and, on, with, at, from, as, now, score, stands, " +
                                "moves, takes, bowls, delivers, of, runs, wickets, overs, current, innings, top, scorer, " +
                                "leading, batter, leader, leads, so, far, total, per, there, were, was, recorded, run, " +
                                "in, this, over, by. Put all names, outcomes and numbers in placeholders. Do not add claims.",
                                job.facts(), Set.of("LINE")).get("LINE");
                        store.complete(job, FactTemplate.render(template, job.facts()));
                    } catch (RuntimeException ex) {
                        log.warn("Commentary generation failed for ball {}: {}", job.ballId(), ex.getMessage());
                        store.failed(job);
                    }
                } catch (RuntimeException ex) {
                    log.error("Commentary queue claim failed", ex);
                } finally { slots.release(); }
            });
        }
    }

    @PreDestroy
    public void shutdown() { workers.shutdownNow(); }
}
