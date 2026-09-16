package dev.buglocator.search;

import dev.buglocator.code.CodeChunk;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Turns code and bug reports into vectors, and computes each distinct piece of code only once. */
public class Embedder {
    private static final Logger log = LoggerFactory.getLogger(Embedder.class);
    /** The model reads 2048 tokens. The start of a method (Javadoc, signature) says most about it. */
    private static final int MAX_CHARS = 5000;
    private static final int BATCH = 32;

    private final EmbeddingModel model;
    private final EmbeddingCache cache;

    public Embedder(EmbeddingModel model, EmbeddingCache cache) {
        this.model = model;
        this.cache = cache;
    }

    public List<float[]> embed(List<CodeChunk> chunks) {
        List<String> inputs = chunks.stream().map(Embedder::documentPrompt).toList();
        List<String> missing =
                new ArrayList<>(new LinkedHashSet<>(inputs.stream().filter(i -> !cache.contains(i)).toList()));
        for (int from = 0; from < missing.size(); from += BATCH) {
            List<String> batch = missing.subList(from, Math.min(from + BATCH, missing.size()));
            var vectors = model.embedAll(batch.stream().map(TextSegment::from).toList()).content();
            for (int i = 0; i < batch.size(); i++) {
                cache.put(batch.get(i), normalize(vectors.get(i).vector()));
            }
            if (from / BATCH % 20 == 0) {
                log.info("Embedded {} of {} new chunks", from + batch.size(), missing.size());
            }
        }
        return inputs.stream().map(cache::get).toList();
    }

    public float[] embed(String report) {
        return normalize(model.embed("task: code retrieval | query: " + cut(report)).content().vector());
    }

    /** The prefixes are the ones EmbeddingGemma was trained with. */
    private static String documentPrompt(CodeChunk chunk) {
        return "title: " + chunk.name() + " | text: " + cut(chunk.text());
    }

    private static String cut(String text) {
        return text.length() <= MAX_CHARS ? text : text.substring(0, MAX_CHARS);
    }

    private static float[] normalize(float[] vector) {
        double sum = 0;
        for (float v : vector) {
            sum += v * v;
        }
        float length = (float) Math.sqrt(sum);
        float[] unit = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            unit[i] = length == 0 ? 0 : vector[i] / length;
        }
        return unit;
    }
}
