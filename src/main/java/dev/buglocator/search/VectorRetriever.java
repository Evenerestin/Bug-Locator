package dev.buglocator.search;

import dev.buglocator.code.CodeChunk;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Semantic search. It compares the report with every vector: a few thousand take milliseconds, and unlike an
 * approximate index the result is exact, so an evaluation measures the model and not the index.
 */
public class VectorRetriever implements Retriever {
    private final List<CodeChunk> chunks;
    private final List<float[]> vectors;
    private final Embedder embedder;

    public VectorRetriever(List<CodeChunk> chunks, Embedder embedder) {
        this.chunks = chunks;
        this.embedder = embedder;
        this.vectors = embedder.embed(chunks);
    }

    @Override
    public List<Hit> search(String report, int limit) {
        float[] query = embedder.embed(report);
        return IntStream.range(0, chunks.size())
                .mapToObj(i -> new Hit(chunks.get(i), dot(query, vectors.get(i))))
                .sorted(Comparator.comparingDouble(Hit::score).reversed())
                .limit(limit)
                .toList();
    }

    /** Equal to cosine similarity, because all vectors have length 1. */
    private static double dot(float[] a, float[] b) {
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += a[i] * b[i];
        }
        return sum;
    }
}
