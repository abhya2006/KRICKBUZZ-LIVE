package com.krickbuzz.live;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.krickbuzz.live.controller.DeliveryController;
import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.service.DeliveryService;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DeliveryReplayTest {
    @Test
    void restReplayIncludesAllPagesUpToTheInitialHead() throws Exception {
        var service = mock(DeliveryService.class);
        var match = new DeliveryService.MatchRef(UUID.randomUUID(), "demo");
        when(service.resolve("demo")).thenReturn(match);
        when(service.latestSequence(match)).thenReturn(405L);
        when(service.readAfter(match, 0)).thenReturn(balls(1, 200));
        when(service.readAfter(match, 200)).thenReturn(balls(201, 400));
        when(service.readAfter(match, 400)).thenReturn(balls(401, 410));
        var json = new ObjectMapper().registerModule(new JavaTimeModule());
        var output = new ByteArrayOutputStream();
        new DeliveryController(service, json).balls("demo", 0).getBody().writeTo(output);
        var replay = json.readTree(output.toByteArray()).path("balls");
        assertEquals(405, replay.size());
        assertEquals(1, replay.get(0).path("seq").asInt());
        assertEquals(405, replay.get(404).path("seq").asInt());
    }

    private List<DeliveryDto> balls(long first, long last) {
        return LongStream.rangeClosed(first, last).mapToObj(sequence -> new DeliveryDto(
                sequence, "demo", 1, 1, 1, 1, true, 0, 0, null, false, null,
                "Batter", "Bowler", "Dot ball", 0, 0, 1, "0.1", 0, null, Instant.EPOCH)).toList();
    }
}
