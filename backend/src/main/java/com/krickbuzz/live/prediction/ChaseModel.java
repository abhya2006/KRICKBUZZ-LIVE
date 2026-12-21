package com.krickbuzz.live.prediction;

import java.util.List;

/** Regularized logistic regression fitted to completed T20 chase snapshots. */
public final class ChaseModel {
    public record Sample(int runs, int wickets, int balls, int target, boolean won) {}
    private final double[] weights;

    private ChaseModel(double[] weights) { this.weights = weights; }

    static double[] features(int runs, int wickets, int balls, int target) {
        int remaining = Math.max(1, 120 - balls);
        double required = Math.min(4.0, Math.max(0, target - runs) / (double) remaining);
        return new double[]{1, required - 1, wickets / 10.0, balls / 120.0,
                target / 180.0 - 1, (wickets / 10.0) * (balls / 120.0)};
    }

    public static ChaseModel train(List<Sample> samples) {
        double[] w = new double[6];
        double[][] x = samples.stream().map(s -> features(s.runs(), s.wickets(), s.balls(), s.target())).toArray(double[][]::new);
        for (int epoch = 0; epoch < 350; epoch++) {
            double[] gradient = new double[w.length];
            for (int i = 0; i < samples.size(); i++) {
                double error = sigmoid(dot(w, x[i])) - (samples.get(i).won() ? 1 : 0);
                for (int j = 0; j < w.length; j++) gradient[j] += error * x[i][j];
            }
            for (int j = 0; j < w.length; j++)
                w[j] -= 0.12 * (gradient[j] / samples.size() + (j == 0 ? 0 : 0.015 * w[j]));
        }
        return new ChaseModel(w);
    }

    public double probability(int runs, int wickets, int balls, int target) {
        if (runs >= target) return 1;
        if (wickets >= 10 || balls >= 120) return 0;
        return sigmoid(dot(weights, features(runs, wickets, balls, target)));
    }

    private static double dot(double[] a, double[] b) {
        double result = 0;
        for (int i = 0; i < a.length; i++) result += a[i] * b[i];
        return result;
    }
    private static double sigmoid(double x) { return 1 / (1 + Math.exp(-x)); }
}
