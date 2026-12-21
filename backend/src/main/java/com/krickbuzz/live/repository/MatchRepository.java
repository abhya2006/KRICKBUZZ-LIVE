package com.krickbuzz.live.repository;

import com.krickbuzz.live.entity.Match;
import com.krickbuzz.live.entity.MatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchRepository extends JpaRepository<Match, UUID> {

    Optional<Match> findByPublicId(String publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.publicId = :publicId")
    Optional<Match> findForSimulation(@Param("publicId") String publicId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from Match m where m.id = :id")
    Optional<Match> findForPrediction(@Param("id") UUID id);

    List<Match> findByStatusOrderByScheduledAtAsc(MatchStatus status);

    List<Match> findByStatusInOrderByScheduledAtAsc(Collection<MatchStatus> statuses);
}
