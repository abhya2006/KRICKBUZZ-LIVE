package com.krickbuzz.live.stream;

import com.krickbuzz.live.dto.DeliveryDto;

import java.util.UUID;

/** A committed delivery hint. PostgreSQL remains authoritative for replay and gap repair. */
public record DeliverySignal(UUID matchId, DeliveryDto delivery) {
    public long sequence() { return delivery.sequence(); }
}
