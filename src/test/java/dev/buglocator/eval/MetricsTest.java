package dev.buglocator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class MetricsTest {
    private static final List<String> RANKED = List.of("a", "b", "c", "d");

    @Test
    void recallCountsRelevantItemsAmongTheFirstResults() {
        assertThat(Metrics.recallAt(2, RANKED, List.of("b", "d"))).isEqualTo(0.5);
        assertThat(Metrics.recallAt(10, RANKED, List.of("b", "d"))).isEqualTo(1);
    }

    @Test
    void reciprocalRankLooksAtTheFirstRelevantResult() {
        assertThat(Metrics.reciprocalRank(RANKED, List.of("d", "b"))).isEqualTo(0.5);
        assertThat(Metrics.reciprocalRank(RANKED, List.of("x"))).isZero();
    }

    @Test
    void confidenceIntervalSurroundsTheMean() {
        var interval = Metrics.bootstrap(new double[] {0, 1, 1, 0, 1, 1, 0, 1});

        assertThat(interval.mean()).isEqualTo(0.625);
        assertThat(interval.low()).isBetween(0.1, 0.5);
        assertThat(interval.high()).isBetween(0.75, 1.0);
    }
}
