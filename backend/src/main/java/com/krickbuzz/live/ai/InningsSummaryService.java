package com.krickbuzz.live.ai;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import jakarta.annotation.PreDestroy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Generates and persists three fact-grounded highlights after an innings ends. */
@Service
public class InningsSummaryService {
    private final JdbcTemplate jdbc;
    private final GeminiClient gemini;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    public InningsSummaryService(JdbcTemplate jdbc, GeminiClient gemini) { this.jdbc = jdbc; this.gemini = gemini; }

    @Transactional
    public void enqueue(UUID matchId, int cycle, int innings) {
        jdbc.update("insert into innings_summaries(id,match_id,cycle_number,innings_number) values (?,?,?,?) on conflict do nothing",
                UUID.randomUUID(), matchId, cycle, innings);
    }

    @Scheduled(fixedDelay = 1500)
    public void poll() {
        if (!gemini.configured()) {
            jdbc.update("update innings_summaries set status='UNAVAILABLE', updated_at=now() where status='PENDING' and attempts=0");
            return;
        }
        for (int i = 0; i < 1; i++) {
            UUID id = claim();
            if (id == null) return;
            worker.submit(() -> generate(id));
        }
    }

    @Transactional
    protected UUID claim() {
        jdbc.update("update innings_summaries set status='FAILED',updated_at=now() where status='PROCESSING' and attempts>=5 and updated_at < now()-interval '60 seconds'");
        List<UUID> ids = jdbc.query("""
                with next as (select id from innings_summaries where attempts < 5 and
                  ((status='PENDING' and next_attempt_at <= now()) or (status='PROCESSING' and updated_at < now()-interval '60 seconds'))
                  order by created_at for update skip locked limit 1)
                update innings_summaries s set attempts=s.attempts+1,status='PROCESSING',updated_at=now()
                from next where s.id=next.id returning s.id
                """, (rs, n) -> rs.getObject(1, UUID.class));
        return ids.isEmpty() ? null : ids.getFirst();
    }

    private void generate(UUID id) {
        try {
            Context context = jdbc.queryForObject("""
                    select s.match_id,s.cycle_number,s.innings_number,
                      coalesce(sum(b.runs+b.extras),0),coalesce(max(b.innings_wickets),0),coalesce(max(b.legal_balls),0)
                    from innings_summaries s left join balls b on b.match_id=s.match_id
                      and b.cycle_number=s.cycle_number and b.innings=s.innings_number
                    where s.id=? group by s.match_id,s.cycle_number,s.innings_number
                    """, (rs, n) -> new Context(rs.getObject(1, UUID.class), rs.getInt(2), rs.getInt(3),
                    rs.getInt(4), rs.getInt(5), rs.getInt(6)), id);
            Map<String, String> facts = new LinkedHashMap<>();
            facts.put("SCORE", context.runs + "/" + context.wickets + " after " + context.legalBalls / 6 + "." + context.legalBalls % 6 + " overs");
            var batter = jdbc.query("select batsman_name,sum(runs) as total from balls where match_id=? and cycle_number=? and innings=? group by batsman_name order by total desc,batsman_name limit 1",
                    (rs, n) -> rs.getString(1) + " scored " + rs.getLong(2) + " batter runs", context.matchId, context.cycle, context.innings);
            facts.put("TOP_BATTER", batter.isEmpty() ? "No batter runs recorded" : batter.getFirst());
            var over = jdbc.query("select over_number,sum(runs+extras) as total from balls where match_id=? and cycle_number=? and innings=? group by over_number order by total desc,over_number limit 1",
                    (rs, n) -> "Over " + rs.getInt(1) + " produced " + rs.getLong(2) + " team runs", context.matchId, context.cycle, context.innings);
            facts.put("TOP_OVER", over.isEmpty() ? "No over data recorded" : over.getFirst());
            var output = gemini.templates("Create exactly three concise innings highlights from these verified facts. HIGHLIGHT_1 must use {VALUE} exactly once and discuss the score, HIGHLIGHT_2 must use {VALUE} exactly once and discuss the batter, HIGHLIGHT_3 must use {VALUE} exactly once and discuss the over. Add only short connective words and never add names, numbers or claims outside the specified placeholder.", facts,
                    java.util.Set.of("HIGHLIGHT_1", "HIGHLIGHT_2", "HIGHLIGHT_3"));
            String one = FactTemplate.renderStatistic(output.get("HIGHLIGHT_1"), "SCORE", facts.get("SCORE"));
            String two = FactTemplate.renderStatistic(output.get("HIGHLIGHT_2"), "TOP_BATTER", facts.get("TOP_BATTER"));
            String three = FactTemplate.renderStatistic(output.get("HIGHLIGHT_3"), "TOP_OVER", facts.get("TOP_OVER"));
            jdbc.update("update innings_summaries set status='DONE',highlight_one=?,highlight_two=?,highlight_three=?,updated_at=now() where id=?",
                    one, two, three, id);
        } catch (RuntimeException ex) {
            jdbc.update("update innings_summaries set status=case when attempts>=5 then 'FAILED' else 'PENDING' end,next_attempt_at=now()+(least(300,power(2,attempts)::int*2)*interval '1 second'),updated_at=now() where id=?", id);
        }
    }

    public List<Summary> get(UUID matchId, Integer cycle, Integer innings) {
        String sql = "select cycle_number,innings_number,status,highlight_one,highlight_two,highlight_three from innings_summaries where match_id=?" +
                (cycle == null ? " order by cycle_number desc,innings_number desc limit 8" : " and cycle_number=? and innings_number=?");
        if (cycle == null) return jdbc.query(sql, (rs,n) -> map(rs.getInt(1),rs.getInt(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)), matchId);
        return jdbc.query(sql, (rs,n) -> map(rs.getInt(1),rs.getInt(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getString(6)), matchId, cycle, innings);
    }

    private Summary map(int cycle,int innings,String status,String a,String b,String c) {
        return new Summary(cycle, innings, status, java.util.stream.Stream.of(a,b,c).filter(v -> v != null && !v.isBlank()).toList());
    }
    @PreDestroy
    public void shutdown() { worker.shutdownNow(); }
    private record Context(UUID matchId,int cycle,int innings,int runs,int wickets,int legalBalls) {}
    public record Summary(int cycle,int innings,String status,List<String> highlights) {}
}
