package dev.buglocator.search;

import dev.buglocator.code.CodeChunk;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Merges keyword and semantic results with weighted reciprocal rank fusion. It uses positions instead of scores,
 * because BM25 scores and cosine similarities are on different scales.
 */
public class HybridRetriever implements Retriever {
    /** The usual constant from the paper that introduced the method. It softens the lead of the first places. */
    private static final int RANK_CONSTANT = 60;
    private static final int CANDIDATES = 100;

    private final Retriever keywords;
    private final Retriever vectors;
    private final double vectorWeight;

    /** @param vectorWeight from 0 (keywords only) to 1 (vectors only) */
    public HybridRetriever(Retriever keywords, Retriever vectors, double vectorWeight) {
        this.keywords = keywords;
        this.vectors = vectors;
        this.vectorWeight = vectorWeight;
    }

    @Override
    public List<Hit> search(String report, int limit) {
        int depth = Math.max(limit, CANDIDATES);
        Map<CodeChunk, Double> scores = new LinkedHashMap<>();
        add(scores, keywords.search(report, depth), 1 - vectorWeight);
        add(scores, vectors.search(report, depth), vectorWeight);
        return scores.entrySet().stream()
                .map(entry -> new Hit(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingDouble(Hit::score).reversed())
                .limit(limit)
                .toList();
    }

    private static void add(Map<CodeChunk, Double> scores, List<Hit> hits, double weight) {
        for (int i = 0; i < hits.size(); i++) {
            scores.merge(hits.get(i).chunk(), weight / (RANK_CONSTANT + i + 1), Double::sum);
        }
    }
}
