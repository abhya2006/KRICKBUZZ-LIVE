package com.krickbuzz.live.repository;

import com.krickbuzz.live.entity.Ball;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BallRepository extends JpaRepository<Ball, UUID> {

    @Query("""
        select b.batsmanName as name, sum(b.runs) as runs from Ball b
        where b.match.id = :matchId and b.cycleNumber = :cycle and b.innings = :innings
          and b.sequenceNumber <= :sequence
        group by b.batsmanName order by sum(b.runs) desc, b.batsmanName asc
        """)
    List<BatterRuns> batterRuns(@Param("matchId") UUID matchId, @Param("cycle") int cycle,
                                @Param("innings") int innings, @Param("sequence") long sequence);

    interface BatterRuns { String getName(); Long getRuns(); }

    @Query("select sum(b.runs + b.extras) from Ball b where b.match.id = :matchId and b.cycleNumber = :cycle and b.innings = :innings and b.overNumber = :overNumber")
    Long sumOverRuns(@Param("matchId") UUID matchId, @Param("cycle") int cycle,
                     @Param("innings") int innings, @Param("overNumber") int overNumber);

    Optional<Ball> findTopByMatchIdOrderBySequenceNumberDesc(UUID matchId);
    Optional<Ball> findTopByMatchIdAndCycleNumberAndInningsAndSequenceNumberLessThanEqualOrderBySequenceNumberDesc(
            UUID matchId, Integer cycleNumber, Integer innings, Long sequenceNumber);
    List<Ball> findByMatchIdAndCycleNumberAndSequenceNumberLessThanEqualOrderBySequenceNumberAsc(
            UUID matchId, Integer cycleNumber, Long sequenceNumber);
    List<Ball> findByMatchIdOrderBySequenceNumberDesc(UUID matchId, Pageable pageable);
    List<Ball> findByMatchIdAndSequenceNumberGreaterThanOrderBySequenceNumberAsc(
            UUID matchId, long sequenceNumber, Pageable pageable);

    List<Ball> findByMatchIdOrderByInningsAscOverNumberAscBallNumberAsc(UUID matchId);

    List<Ball> findByMatchIdAndInningsOrderByOverNumberAscBallNumberAsc(UUID matchId, Integer innings);
}
