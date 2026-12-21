package com.krickbuzz.live.engine;

public enum OverBucket {
    LOW, MEDIUM, HIGH;

    public static OverBucket forRuns(long runs) {
        if (runs < 0) throw new IllegalArgumentException("Runs must be nonnegative");
        return runs <= 5 ? LOW : runs <= 10 ? MEDIUM : HIGH;
    }

    public int pointsFor(long actualRuns) {
        int distance = Math.abs(ordinal() - forRuns(actualRuns).ordinal());
        return distance == 0 ? 10 : distance == 1 ? 3 : 0;
    }
}
