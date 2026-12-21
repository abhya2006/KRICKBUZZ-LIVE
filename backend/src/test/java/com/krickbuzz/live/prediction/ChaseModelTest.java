package com.krickbuzz.live.prediction;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import static org.junit.jupiter.api.Assertions.*;

class ChaseModelTest {
    @Test void learnsFromOutcomesAndHonoursTerminalStates() {
        var samples = new ArrayList<ChaseModel.Sample>();
        for (int i = 0; i < 50; i++) {
            samples.add(new ChaseModel.Sample(145, 2, 90, 155, true));
            samples.add(new ChaseModel.Sample(80, 8, 95, 170, false));
        }
        var model = ChaseModel.train(samples);
        assertTrue(model.probability(145, 2, 90, 155) > model.probability(80, 8, 95, 170));
        assertEquals(1, model.probability(160, 4, 100, 160));
        assertEquals(0, model.probability(100, 10, 80, 160));
        assertEquals(0, model.probability(150, 5, 120, 160));
    }
}
