package com.krickbuzz.live.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krickbuzz.live.dto.DeliveryDto;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DeliverySignalTest {
    @Test
    void redisPayloadPreservesCommittedDeliveryForDirectFanout() throws Exception {
        var dto = new DeliveryDto(7, "demo", 1, 2, 3, 4, true, 4, 0, null,
                false, null, "Batter", "Bowler", "Boundary for four", 78, 2, 10,
                "1.4", 7.8, 150, Instant.parse("2026-12-24T12:00:00Z"));
        var signal = new DeliverySignal(UUID.randomUUID(), dto);
        var json = new ObjectMapper().findAndRegisterModules();

        DeliverySignal restored = json.readValue(json.writeValueAsBytes(signal), DeliverySignal.class);

        assertEquals(signal.matchId(), restored.matchId());
        assertEquals(7, restored.sequence());
        assertEquals("demo", restored.delivery().matchId());
        assertEquals("Boundary for four", restored.delivery().commentary());
    }
}
