package com.krickbuzz.live.service;

public class MatchNotFoundException extends RuntimeException {
    public MatchNotFoundException(String id) {
        super("Match not found: " + id);
    }
}
