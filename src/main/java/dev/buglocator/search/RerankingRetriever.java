package dev.buglocator.search;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.scoring.ScoringModel;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Lets a slower model, which reads the report and the code together, reorder the best candidates. */
public class RerankingRetriever implements Retriever {
    private static final int MAX_CHARS = 2000;
    private static final int BATCH = 5;

    private final Retriever first;
    private final ScoringModel model;
    private final int candidates;

    public RerankingRetriever(Retriever first, ScoringModel model, int candidates) {
        this.first = first;
        this.model = model;
        this.candidates = candidates;
    }

    @Override
    public List<Hit> search(String report, int limit) {
        List<Hit> hits = first.search(report, Math.max(limit, candidates));
        List<Hit> head = hits.subList(0, Math.min(candidates, hits.size()));
        List<Hit> result = new ArrayList<>();
        for (int from = 0; from < head.size(); from += BATCH) {
            List<Hit> batch = head.subList(from, Math.min(from + BATCH, head.size()));
            var texts = batch.stream()
                    .map(hit -> TextSegment.from(cut(hit.chunk().name() + "\n" + hit.chunk().text())))
                    .toList();
            List<Double> scores = model.scoreAll(texts, cut(report)).content();
            for (int i = 0; i < batch.size(); i++) {
                result.add(new Hit(batch.get(i).chunk(), scores.get(i)));
            }
        }
        result.sort(Comparator.comparingDouble(Hit::score).reversed());
        result.addAll(hits.subList(head.size(), hits.size()));
        return result.stream().limit(limit).toList();
    }

    private static String cut(String text) {
        return text.length() <= MAX_CHARS ? text : text.substring(0, MAX_CHARS);
    }
}
