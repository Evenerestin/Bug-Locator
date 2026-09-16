package dev.buglocator.eval;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Random;

final class Metrics {
    private static final int RESAMPLES = 10_000;

    /** @param low lower end of the 95% confidence interval */
    record Interval(double mean, double low, double high) {}

    private Metrics() {}

    /** Share of the relevant items that appear among the first {@code k}. */
    static <T> double recallAt(int k, List<T> ranked, Collection<T> relevant) {
        List<T> top = ranked.subList(0, Math.min(k, ranked.size()));
        return (double) relevant.stream().filter(top::contains).count() / relevant.size();
    }

    /** 1 when the first result is relevant, 1/2 when the second is, and so on. */
    static <T> double reciprocalRank(List<T> ranked, Collection<T> relevant) {
        for (int i = 0; i < ranked.size(); i++) {
            if (relevant.contains(ranked.get(i))) {
                return 1.0 / (i + 1);
            }
        }
        return 0;
    }

    static double mean(double[] values) {
        return Arrays.stream(values).average().orElse(Double.NaN);
    }

    /** Percentile bootstrap: how much the mean moves when other bugs of the same kind had been picked. */
    static Interval bootstrap(double[] values) {
        var random = new Random(42);
        double[] means = new double[RESAMPLES];
        for (int i = 0; i < RESAMPLES; i++) {
            double sum = 0;
            for (int j = 0; j < values.length; j++) {
                sum += values[random.nextInt(values.length)];
            }
            means[i] = sum / values.length;
        }
        Arrays.sort(means);
        return new Interval(mean(values), means[(int) (RESAMPLES * 0.025)], means[(int) (RESAMPLES * 0.975)]);
    }
}
