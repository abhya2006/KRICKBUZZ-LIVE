package com.krickbuzz.live.repository;

import com.krickbuzz.live.entity.Prediction;
import com.krickbuzz.live.entity.PredictionStatus;
import com.krickbuzz.live.entity.PredictionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {

    List<Prediction> findByMatchIdAndTypeAndStatus(UUID matchId, PredictionType type, PredictionStatus status);

    @Query("""
        select p.user.id as userId, p.user.username as username, p.user.displayName as displayName,
               sum(p.pointsAwarded) as points,
               sum(case when p.status = :won then 1 else 0 end) as correct
        from Prediction p where p.match.id = :matchId and p.type = :type and p.status <> :voided
        group by p.user.id, p.user.username, p.user.displayName
        """)
    List<LeaderboardRow> leaderboard(@Param("matchId") UUID matchId, @Param("type") PredictionType type,
                                     @Param("won") PredictionStatus won, @Param("voided") PredictionStatus voided);

    interface LeaderboardRow {
        UUID getUserId();
        String getUsername();
        String getDisplayName();
        Long getPoints();
        Long getCorrect();
    }

    List<Prediction> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<Prediction> findByMatchIdOrderByCreatedAtDesc(UUID matchId);
}
