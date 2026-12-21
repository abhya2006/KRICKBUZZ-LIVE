package com.krickbuzz.live;

import com.krickbuzz.live.ai.FactTemplate;
import com.krickbuzz.live.ai.GeminiException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FactTemplateTest {
    @Test
    void rendersOnlyProvidedFacts() {
        assertEquals("The run rate is 8.50.", FactTemplate.render("The run rate is {VALUE}.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("The run rate is 9.00.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("The run rate is {OTHER}.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("The leader scored a century with {VALUE}.", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.render("{VALUE} and {VALUE}", Map.of("VALUE", "8.50")));
        assertThrows(GeminiException.class, () -> FactTemplate.renderStatistic("The top scorer is {VALUE}.", "WICKETS", "3"));
    }
}
