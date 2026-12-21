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
    private final CommentaryStore store;
    private final GeminiClient gemini;
    private final ExecutorService workers = Executors.newFixedThreadPool(2);
    private final Semaphore slots = new Semaphore(2);

    public CommentaryWorker(CommentaryStore store, GeminiClient gemini) { this.store = store; this.gemini = gemini; }

    @Scheduled(fixedDelay = 1000)
    public void tick() {
        if (!gemini.configured()) return;
        for (int i = 0; i < 2 && slots.tryAcquire(); i++) {
            workers.submit(() -> {
                try {
                    var job = store.claim();
                    if (job == null) return;
                    try {
                        var template = gemini.templates("Write one concise cricket commentary line. Return LINE using each " +
                                "placeholder {BOWLER}, {BATTER}, {OUTCOME} exactly once. Use only simple connective words; " +
                                "put all facts in placeholders. Do not add names, numbers or claims.", job.facts(), Set.of("LINE")).get("LINE");
                        store.complete(job, FactTemplate.render(template, job.facts()));
                    } catch (RuntimeException ex) { store.failed(job); }
                } finally { slots.release(); }
            });
        }
    }

    @PreDestroy
    public void shutdown() { workers.shutdownNow(); }
}
