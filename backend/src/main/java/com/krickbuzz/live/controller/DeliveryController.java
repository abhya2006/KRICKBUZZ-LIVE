package com.krickbuzz.live.controller;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.krickbuzz.live.dto.DeliveryDto;
import com.krickbuzz.live.service.DeliveryService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.util.List;

@RestController
public class DeliveryController {
    private final DeliveryService deliveries;
    private final ObjectMapper json;

    public DeliveryController(DeliveryService deliveries, ObjectMapper json) {
        this.deliveries = deliveries;
        this.json = json;
    }

    @GetMapping("/api/matches/{id}/balls")
    public ResponseEntity<StreamingResponseBody> balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
        if (since < 0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "since must be nonnegative");
        var match = deliveries.resolve(id);
        long last = deliveries.latestSequence(match);
        var writer = json.writer().without(SerializationFeature.FLUSH_AFTER_WRITE_VALUE);
        StreamingResponseBody body = output -> {
            try (JsonGenerator generator = json.getFactory().createGenerator(output)) {
                generator.disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET);
                generator.writeStartObject();
                generator.writeArrayFieldStart("balls");
                long cursor = since;
                while (cursor < last) {
                    long previous = cursor;
                    var batch = deliveries.readAfter(match, cursor);
                    if (batch.isEmpty()) break;
                    for (var ball : batch) {
                        if (ball.sequence() > last) break;
                        writer.writeValue(generator, ball);
                        cursor = ball.sequence();
                    }
                    if (cursor == previous) break;
                }
                generator.writeEndArray();
                generator.writeEndObject();
            }
        };
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON).body(body);
    }

    public record BallPage(List<DeliveryDto> balls) {}

    @GetMapping("/api/matches/{id}/snapshot")
    public BallPage snapshot(@PathVariable String id) {
        return new BallPage(deliveries.recent(deliveries.resolve(id)));
    }
}
