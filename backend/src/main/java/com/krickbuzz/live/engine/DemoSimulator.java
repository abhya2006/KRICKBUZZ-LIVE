package com.krickbuzz.live.engine;

import com.krickbuzz.live.service.DeliveryService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true", matchIfMissing = true)
public class DemoSimulator {
    private final DeliveryService deliveries;

    public DemoSimulator(DeliveryService deliveries) { this.deliveries = deliveries; }

    @Scheduled(fixedRate = 2500)
    public void tick() { deliveries.simulateAutomatic(); }
}

