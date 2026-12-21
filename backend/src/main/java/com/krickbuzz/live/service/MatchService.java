package com.krickbuzz.live.service;

import com.krickbuzz.live.dto.MatchDto;
import com.krickbuzz.live.entity.Match;
import com.krickbuzz.live.repository.MatchRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class MatchService {
    private final MatchRepository repository;

    public MatchService(MatchRepository repository) {
        this.repository = repository;
    }

    public List<MatchDto> list() {
        return repository.findAll(Sort.by(Sort.Direction.ASC, "scheduledAt"))
                .stream().map(MatchDto::from).toList();
    }

    public MatchDto detail(String id) {
        Match match = repository.findByPublicId(id).or(() -> findByUuid(id))
                .orElseThrow(() -> new MatchNotFoundException(id));
        return MatchDto.from(match);
    }

    private Optional<Match> findByUuid(String id) {
        try {
            return repository.findById(UUID.fromString(id));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }
}
