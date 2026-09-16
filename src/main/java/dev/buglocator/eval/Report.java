package dev.buglocator.eval;

import dev.buglocator.eval.Evaluator.Outcome;
import dev.buglocator.eval.Evaluator.Variant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToDoubleFunction;

/** Formats evaluation results as Markdown tables. */
final class Report {

    private Report() {}

    static String table(Map<Variant, List<Outcome>> results) {
        var out = new StringBuilder("""
                | Search | Recall@5 (95% CI) | not named | named | Recall@1 | Recall@10 | MRR | Method recall@5 | Median time |
                |---|---|---|---|---|---|---|---|---|
                """);
        results.forEach((variant, outcomes) -> {
            var recall = Metrics.bootstrap(values(outcomes, Outcome::recallAt5));
            double[] methods = outcomes.stream().map(Outcome::methodRecall).filter(Objects::nonNull)
                    .mapToDouble(Double::doubleValue).toArray();
            double[] times = outcomes.stream().mapToDouble(Outcome::millis).sorted().toArray();
            out.append(String.format(Locale.ROOT,
                    "| %s | **%s** (%s-%s) | %s | %s | %s | %s | %.2f | %s | %.0f ms |%n",
                    variant.name(), percent(recall.mean()), percent(recall.low()), percent(recall.high()),
                    percent(Metrics.mean(values(outcomes.stream().filter(o -> !o.named()).toList(), Outcome::recallAt5))),
                    percent(Metrics.mean(values(outcomes.stream().filter(Outcome::named).toList(), Outcome::recallAt5))),
                    percent(Metrics.mean(values(outcomes, Outcome::recallAt1))),
                    percent(Metrics.mean(values(outcomes, Outcome::recallAt10))),
                    Metrics.mean(values(outcomes, Outcome::reciprocalRank)),
                    percent(Metrics.mean(methods)),
                    times[times.length / 2]));
        });
        return out.toString();
    }

    /** Compares on the same bugs, which shows smaller differences than two separate intervals. */
    static String differences(Map<Variant, List<Outcome>> results) {
        var baseline = results.entrySet().iterator().next();
        var out = new StringBuilder("Difference in recall@5 from " + baseline.getKey().name()
                + ", on the same bugs, in percentage points:\n\n");
        results.forEach((variant, outcomes) -> {
            if (variant.equals(baseline.getKey())) {
                return;
            }
            double[] differences = new double[outcomes.size()];
            for (int i = 0; i < differences.length; i++) {
                differences[i] = outcomes.get(i).recallAt5() - baseline.getValue().get(i).recallAt5();
            }
            var interval = Metrics.bootstrap(differences);
            out.append(String.format(Locale.ROOT, "- %s: %+.1f (95%% CI %+.1f to %+.1f)%n", variant.name(),
                    100 * interval.mean(), 100 * interval.low(), 100 * interval.high()));
        });
        return out.toString();
    }

    private static double[] values(List<Outcome> outcomes, ToDoubleFunction<Outcome> value) {
        return outcomes.stream().mapToDouble(value).toArray();
    }

    private static String percent(double share) {
        return Double.isNaN(share) ? "-" : String.format(Locale.ROOT, "%.0f%%", 100 * share);
    }
}
