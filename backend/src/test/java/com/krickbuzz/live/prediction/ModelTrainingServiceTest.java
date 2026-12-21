package com.krickbuzz.live.prediction;

import com.krickbuzz.live.repository.TrainingSampleRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ModelTrainingServiceTest {
    private static final String HEADER = "match_id,match_date,balls,runs,wickets,target,chase_won\n";

    @Test void acceptsValidGroupedCsvAndReplacesTrainingSet() {
        var repository = new CapturingRepository();
        var service = new ModelTrainingService("secret", repository);
        var csv = new StringBuilder(HEADER);
        for (int match = 1; match <= 10; match++) {
            boolean won = match % 2 == 0;
            for (int ball : new int[]{20, 40, 60, 80}) {
                int runs = Math.min(145, ball + match * 2);
                csv.append("match-").append(match).append(",2025-04-")
                        .append(String.format("%02d", match)).append(',').append(ball).append(',')
                        .append(runs).append(",2,160,").append(won).append('\n');
            }
        }
        var file = new MockMultipartFile("file", "matches.csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8));

        var result = service.replace("secret", file);

        assertEquals(10, result.trainingMatches());
        assertEquals(40, result.snapshots());
        assertEquals(40, repository.saved.size());
    }

    @Test void rejectsWrongTokenBeforeTouchingData() {
        var repository = new CapturingRepository();
        var service = new ModelTrainingService("secret", repository);
        var file = new MockMultipartFile("file", "matches.csv", "text/csv", HEADER.getBytes(StandardCharsets.UTF_8));

        var error = assertThrows(TrainingDataException.class, () -> service.replace("wrong", file));

        assertEquals(403, error.status());
        assertTrue(repository.saved.isEmpty());
    }

    @Test void rejectsDataWithoutBothOutcomes() {
        var repository = new CapturingRepository();
        var service = new ModelTrainingService("secret", repository);
        var csv = new StringBuilder(HEADER);
        for (int match = 1; match <= 10; match++) for (int ball : new int[]{20, 40, 60, 80})
            csv.append("match-").append(match).append(",2025-04-")
                    .append(String.format("%02d", match)).append(',').append(ball).append(",50,2,160,true\n");
        var file = new MockMultipartFile("file", "matches.csv", "text/csv", csv.toString().getBytes(StandardCharsets.UTF_8));

        var error = assertThrows(TrainingDataException.class, () -> service.replace("secret", file));

        assertEquals(400, error.status());
        assertTrue(error.getMessage().contains("Include matches won and lost"));
        assertTrue(repository.saved.isEmpty());
    }

    private static final class CapturingRepository extends TrainingSampleRepository {
        private List<TrainingSample> saved = List.of();
        private CapturingRepository() { super(null); }
        @Override public void replace(List<TrainingSample> samples) { saved = List.copyOf(samples); }
    }
}
