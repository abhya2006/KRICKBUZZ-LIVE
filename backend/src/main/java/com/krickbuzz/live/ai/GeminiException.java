package com.krickbuzz.live.ai;

public class GeminiException extends RuntimeException {
    private final boolean configured;
    private final boolean rateLimited;
    public GeminiException(boolean configured, String message) { this(configured, message, false); }
    public GeminiException(boolean configured, String message, boolean rateLimited) {
        super(message); this.configured = configured; this.rateLimited = rateLimited;
    }
    public boolean configured() { return configured; }
    public boolean rateLimited() { return rateLimited; }
}
