package com.krickbuzz.live.controller;

import com.krickbuzz.live.dto.MatchDto;
import com.krickbuzz.live.service.MatchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchService service;

    public MatchController(MatchService service) {
        this.service = service;
    }

    @GetMapping
    public List<MatchDto> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public MatchDto detail(@PathVariable String id) {
        return service.detail(id);
    }
}
