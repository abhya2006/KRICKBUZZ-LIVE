package com.krickbuzz.live.repository;

import com.krickbuzz.live.prediction.TrainingSample;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.util.List;

@Repository
public class TrainingSampleRepository {
    private final JdbcTemplate jdbc;
    public TrainingSampleRepository(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional
    public void replace(List<TrainingSample> samples) {
        jdbc.update("delete from ml_training_samples");
        jdbc.batchUpdate("""
            insert into ml_training_samples(match_key, match_date, runs, wickets, legal_balls, target_runs, chase_won)
            values (?, ?, ?, ?, ?, ?, ?)
            """, samples, 500, (statement, sample) -> {
            statement.setString(1, sample.matchKey());
            statement.setDate(2, Date.valueOf(sample.matchDate()));
            statement.setInt(3, sample.runs());
            statement.setInt(4, sample.wickets());
            statement.setInt(5, sample.legalBalls());
            statement.setInt(6, sample.target());
            statement.setBoolean(7, sample.chaseWon());
        });
    }

    public Dataset load() {
        var samples = jdbc.query("""
            select match_key, match_date, runs, wickets, legal_balls, target_runs, chase_won
            from ml_training_samples order by match_date, match_key, legal_balls
            """, (rs, row) -> new TrainingSample(rs.getString(1), rs.getDate(2).toLocalDate(),
                rs.getInt(3), rs.getInt(4), rs.getInt(5), rs.getInt(6), rs.getBoolean(7)));
        if (samples.isEmpty()) return null;
        return new Dataset(samples, (int)samples.stream().map(TrainingSample::matchKey).distinct().count());
    }

    public record Dataset(List<TrainingSample> samples, int matches) {}
}
