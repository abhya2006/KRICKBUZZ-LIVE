package com.krickbuzz.live.prediction;

public class TrainingDataException extends RuntimeException {
    private final int status;
    public TrainingDataException(int status, String message) { super(message); this.status = status; }
    public int status() { return status; }
}
