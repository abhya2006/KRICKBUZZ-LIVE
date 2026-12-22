package com.krickbuzz.live.ai;

import com.krickbuzz.live.entity.Ball;
import com.krickbuzz.live.repository.BallRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CommentaryStore {
    private final JdbcTemplate jdbc;
    private final BallRepository balls;
    private final GeminiClient gemini;

    public CommentaryStore(JdbcTemplate jdbc, BallRepository balls, GeminiClient gemini) {
        this.jdbc = jdbc; this.balls = balls; this.gemini = gemini;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(UUID ballId) {
        jdbc.update("insert into ball_commentary_jobs(ball_id) values (?) on conflict do nothing", ballId);
    }

    @Transactional
    public Job claim() {
        return claim(true);
    }

    /** Claims either the newest live work or the oldest historical work. Two worker lanes
     * keep current commentary near-live while steadily draining the migration backlog. */
    @Transactional
    public Job claim(boolean prioritizeNewest) {
        jdbc.update("""
            update ball_commentary_jobs set status='FAILED', claim_token=null, lease_until=null, updated_at=now()
            where status='PROCESSING' and lease_until <= now() and attempts >= 5
            """);
        UUID token = UUID.randomUUID();
        String order = prioritizeNewest ? "desc" : "asc";
        String sql = """
            with next as (
              select j.ball_id from ball_commentary_jobs j join balls b on b.id=j.ball_id
              where attempts < 5 and ((status='PENDING' and next_attempt_at <= now())
                or (status='PROCESSING' and lease_until <= now()))
              order by b.sequence_number ORDER_DIRECTION, j.next_attempt_at
              for update of j skip locked limit 1
            )
            update ball_commentary_jobs j set status='PROCESSING', attempts=j.attempts+1,
              claim_token=?, lease_until=now()+interval '60 seconds', updated_at=now()
            from next where j.ball_id=next.ball_id returning j.ball_id
            """.replace("ORDER_DIRECTION", order);
        List<UUID> ids = jdbc.query(sql, (rs, n) -> rs.getObject(1, UUID.class), token);
        if (ids.isEmpty()) return null;
        UUID id = ids.getFirst();
        Ball ball = balls.findById(id).orElseThrow();
        return new Job(id, token, facts(ball));
    }

    private Map<String, String> facts(Ball ball) {
        String outcome;
        if (Boolean.TRUE.equals(ball.getIsWicket())) outcome = "a wicket" +
                (ball.getDismissalType() == null ? "" : " (" + ball.getDismissalType().name().toLowerCase(java.util.Locale.ROOT) + ")");
        else if (ball.getExtras() > 0) {
            String kind = ball.getExtraType() == null ? "extras" : ball.getExtraType().name().toLowerCase(java.util.Locale.ROOT);
            outcome = ball.getExtras() + " " + kind + " extra" + (ball.getExtras() == 1 ? "" : "s");
            if (ball.getRuns() > 0) outcome += " and " + ball.getRuns() + " batter runs";
        } else outcome = ball.getRuns() == 0 ? "a dot ball" : ball.getRuns() + (ball.getRuns() == 1 ? " run" : " runs");
        return Map.of("BOWLER", ball.getBowlerName(), "BATTER", ball.getBatsmanName(), "OUTCOME", outcome);
    }

    @Transactional
    public void complete(Job job, String commentary) {
        jdbc.update("""
            update ball_commentary_jobs set status='DONE', commentary=?, claim_token=null, lease_until=null, updated_at=now()
            where ball_id=? and claim_token=?
            """, commentary, job.ballId(), job.token());
    }

    @Transactional
    public void failed(Job job) {
        jdbc.update("""
            update ball_commentary_jobs set status=case when attempts >= 5 then 'FAILED' else 'PENDING' end,
              next_attempt_at=now() + (least(300, power(2, attempts)::int * 2) * interval '1 second'),
              claim_token=null, lease_until=null, updated_at=now() where ball_id=? and claim_token=?
            """, job.ballId(), job.token());
    }

    @Transactional(readOnly = true)
    public List<Line> recent(UUID matchId) {
        return jdbc.query("""
            select b.sequence_number, j.status, j.commentary from balls b
            join ball_commentary_jobs j on j.ball_id=b.id where b.match_id=?
            order by b.sequence_number desc limit 60
            """, (rs, n) -> new Line(rs.getLong(1), !gemini.configured() && "PENDING".equals(rs.getString(2))
                    ? "UNAVAILABLE" : rs.getString(2), rs.getString(3)), matchId);
    }

    public record Job(UUID ballId, UUID token, Map<String, String> facts) {}
    public record Line(long sequence, String status, String commentary) {}
}
