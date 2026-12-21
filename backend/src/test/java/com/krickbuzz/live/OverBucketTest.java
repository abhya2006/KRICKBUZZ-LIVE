package com.krickbuzz.live;

import com.krickbuzz.live.engine.OverBucket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OverBucketTest {
    @Test
    void boundariesAndPoints() {
        assertEquals(OverBucket.LOW, OverBucket.forRuns(0));
        assertEquals(OverBucket.LOW, OverBucket.forRuns(5));
        assertEquals(OverBucket.MEDIUM, OverBucket.forRuns(6));
        assertEquals(OverBucket.MEDIUM, OverBucket.forRuns(10));
        assertEquals(OverBucket.HIGH, OverBucket.forRuns(11));
        assertEquals(10, OverBucket.HIGH.pointsFor(11));
        assertEquals(3, OverBucket.HIGH.pointsFor(10));
        assertEquals(0, OverBucket.HIGH.pointsFor(5));
        assertEquals(3, OverBucket.MEDIUM.pointsFor(0));
        assertThrows(IllegalArgumentException.class, () -> OverBucket.forRuns(-1));
    }
}
