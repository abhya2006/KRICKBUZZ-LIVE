package com.krickbuzz.live;

import com.krickbuzz.live.controller.MatchController;
import com.krickbuzz.live.controller.MatchExceptionHandler;
import com.krickbuzz.live.dto.MatchDto;
import com.krickbuzz.live.entity.MatchFormat;
import com.krickbuzz.live.entity.MatchStatus;
import com.krickbuzz.live.service.MatchNotFoundException;
import com.krickbuzz.live.service.MatchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Instant;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MatchControllerTest {
    private final MatchService service = mock(MatchService.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new MatchController(service))
                .setControllerAdvice(new MatchExceptionHandler()).build();
    }

    @Test
    void listsAndReturnsMatchDetails() throws Exception {
        MatchDto demo = new MatchDto("demo", "India vs Australia — Demo", "India", "Australia",
                "Melbourne Cricket Ground", MatchFormat.T20, MatchStatus.SCHEDULED,
                Instant.parse("2030-01-01T14:00:00Z"), null, null, null, null);
        when(service.list()).thenReturn(List.of(demo));
        when(service.detail("demo")).thenReturn(demo);
        mvc.perform(get("/api/matches")).andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value("demo"));
        mvc.perform(get("/api/matches/demo")).andExpect(status().isOk()).andExpect(jsonPath("$.homeTeam").value("India"));
    }

    @Test
    void missingMatchReturnsNotFound() throws Exception {
        when(service.detail("missing")).thenThrow(new MatchNotFoundException("missing"));
        mvc.perform(get("/api/matches/missing")).andExpect(status().isNotFound());
    }
}
