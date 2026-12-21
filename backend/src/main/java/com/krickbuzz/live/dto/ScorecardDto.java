package com.krickbuzz.live.dto;

import java.util.List;
import java.util.Map;

public record ScorecardDto(int cycle, long sequence, List<Innings> innings, OnField onField) {
    public record OnField(int innings, String striker, String nonStriker, String bowler) { }
    public record Innings(int number, int runs, int wickets, int legalBalls, String overs,
                          double runRate, Integer target, Double requiredRate, Map<String, Integer> extras,
                          List<Batter> batters, List<Bowler> bowlers, List<Over> overSummary, RunMix runMix) { }
    public record Over(int number, int runs, int wickets, int legalBalls, int cumulativeRuns) { }
    public record RunMix(int fours, int sixes, int otherBatRuns, int extras) { }
    public record Batter(String name, int runs, int balls, int fours, int sixes, String dismissal) { }
    public record Bowler(String name, int legalBalls, String overs, int runs, int wickets, double economy) { }
}
