package com.krickbuzz.live.ai;

public class GeminiException extends RuntimeException {
    private final boolean configured;
    public GeminiException(boolean configured, String message) { super(message); this.configured = configured; }
    public boolean configured() { return configured; }
}
