package com.krickbuzz.live.stream;

import java.util.UUID;

/** A wake-up hint. Consumers always read deliveries from PostgreSQL. */
public record DeliverySignal(UUID matchId, long sequence) {}
