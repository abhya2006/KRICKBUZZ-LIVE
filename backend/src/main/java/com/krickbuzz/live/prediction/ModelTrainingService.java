package com.krickbuzz.live.prediction;

import com.krickbuzz.live.repository.TrainingSampleRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Service
public class ModelTrainingService {
    private static final long MAX_BYTES = 5L * 1024 * 1024;
    private static final int MAX_ROWS = 20_000;
    private static final List<String> HEADER = List.of(
            "match_id", "match_date", "balls", "runs", "wickets", "target", "chase_won");
    private final String configuredToken;
    private final TrainingSampleRepository repository;

    public ModelTrainingService(@Value("${app.ml.training-token:}") String token, TrainingSampleRepository repository) {
        this.configuredToken = token == null ? "" : token.trim();
        this.repository = repository;
    }

    public Summary replace(String token, MultipartFile file) {
        authorize(token);
        if (file == null || file.isEmpty()) throw new TrainingDataException(400, "Choose a CSV file first.");
        if (file.getSize() > MAX_BYTES) throw new TrainingDataException(413, "CSV must be 5 MB or smaller.");
        String name = file.getOriginalFilename() == null ? "" : file.getOriginalFilename();
        if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".csv"))
            throw new TrainingDataException(400, "Upload a .csv file.");
        List<TrainingSample> samples = parse(file);
        repository.replace(samples);
        int matches = (int)samples.stream().map(TrainingSample::matchKey).distinct().count();
        return new Summary(matches, samples.size(), "Dataset saved. Win probability will train on these matches.");
    }

    private void authorize(String supplied) {
        if (configuredToken.isEmpty()) throw new TrainingDataException(503,
                "Model training is disabled. Configure ML_TRAINING_TOKEN on the backend.");
        if (supplied == null || !MessageDigest.isEqual(configuredToken.getBytes(StandardCharsets.UTF_8),
                supplied.getBytes(StandardCharsets.UTF_8)))
            throw new TrainingDataException(403, "Training token is incorrect.");
    }

    private List<TrainingSample> parse(MultipartFile file) {
        var result = new ArrayList<TrainingSample>();
        var games = new HashMap<String, Game>();
        var snapshots = new HashSet<String>();
        try (var reader = new BufferedReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            String first = reader.readLine();
            if (first == null) throw new TrainingDataException(400, "CSV is empty.");
            if (first.startsWith("﻿")) first = first.substring(1);
            if (!columns(first).equals(HEADER))
                throw new TrainingDataException(400, "Use the template columns: " + String.join(",", HEADER));
            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) continue;
                if (result.size() == MAX_ROWS) throw new TrainingDataException(413, "CSV can contain at most 20,000 rows.");
                try {
                    var fields = columns(line);
                    if (fields.size() != HEADER.size()) throw invalid(lineNumber, "expected 7 comma-separated fields");
                    String match = fields.get(0);
                    if (!match.matches("[A-Za-z0-9_-]{1,80}")) throw invalid(lineNumber, "invalid match_id");
                    LocalDate date = LocalDate.parse(fields.get(1));
                    int balls = integer(fields.get(2), "balls", lineNumber);
                    int runs = integer(fields.get(3), "runs", lineNumber);
                    int wickets = integer(fields.get(4), "wickets", lineNumber);
                    int target = integer(fields.get(5), "target", lineNumber);
                    boolean won;
                    if (fields.get(6).equalsIgnoreCase("true") || fields.get(6).equals("1") || fields.get(6).equalsIgnoreCase("yes")) won = true;
                    else if (fields.get(6).equalsIgnoreCase("false") || fields.get(6).equals("0") || fields.get(6).equalsIgnoreCase("no")) won = false;
                    else throw invalid(lineNumber, "chase_won must be true or false");
                    if (balls < 0 || balls >= 120 || runs < 0 || wickets < 0 || wickets >= 10 || target <= runs)
                        throw invalid(lineNumber, "use an unfinished T20 chase snapshot with balls 0–119, wickets 0–9, and runs below target");
                    Game game = new Game(date, won, target);
                    Game previous = games.putIfAbsent(match, game);
                    if (previous != null && !previous.equals(game)) throw invalid(lineNumber, "match_id must keep the same date, target and chase result on every row");
                    if (!snapshots.add(match + ":" + balls))
                        throw invalid(lineNumber, "match_id cannot repeat the same balls snapshot");
                    result.add(new TrainingSample(match, date, runs, wickets, balls, target, won));
                } catch (TrainingDataException ex) { throw ex; }
                catch (DateTimeParseException | NumberFormatException ex) {
                    throw invalid(lineNumber, "check the ISO date and numeric fields");
                }
            }
        } catch (IOException ex) { throw new TrainingDataException(400, "Could not read the CSV file."); }
        if (result.size() < 40) throw new TrainingDataException(400, "Provide at least 40 chase snapshots.");
        if (games.size() < 10) throw new TrainingDataException(400, "Provide at least 10 different completed matches.");
        if (games.values().stream().map(Game::won).distinct().count() < 2)
            throw new TrainingDataException(400, "Include matches won and lost by the chasing team.");
        return List.copyOf(result);
    }

    private List<String> columns(String line) {
        return java.util.Arrays.stream(line.split(",", -1)).map(String::trim).toList();
    }
    private int integer(String value, String field, int row) {
        try { return Integer.parseInt(value); }
        catch (NumberFormatException ex) { throw invalid(row, field + " must be a whole number"); }
    }
    private TrainingDataException invalid(int line, String reason) {
        return new TrainingDataException(400, "CSV row " + line + ": " + reason + ".");
    }
    private record Game(LocalDate date, boolean won, int target) {}
    public record Summary(int trainingMatches, int snapshots, String message) {}
}
