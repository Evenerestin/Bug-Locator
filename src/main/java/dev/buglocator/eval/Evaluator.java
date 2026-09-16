package dev.buglocator.eval;

import dev.buglocator.code.CodeChunk;
import dev.buglocator.code.CodeSnapshots;
import dev.buglocator.search.Hit;
import dev.buglocator.search.Retriever;
import dev.buglocator.search.RetrieverFactory;
import dev.buglocator.search.RetrieverFactory.Method;
import dev.buglocator.search.RetrieverFactory.Settings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Runs search methods on bug reports, each against the code as it was just before the fix. */
public class Evaluator {
    private static final Logger log = LoggerFactory.getLogger(Evaluator.class);
    private static final int DEPTH = 300;

    /** One configuration to measure. */
    public record Variant(String name, Method method, Settings settings) {}

    /**
     * @param methodRecall recall among the first 5 methods, or null when the fix changed no existing method
     * @param topFiles the first 5 files, to look at failures
     */
    public record Outcome(
            int issue, boolean named, double recallAt1, double recallAt5, double recallAt10, double reciprocalRank,
            Double methodRecall, double millis, List<String> topFiles, List<String> changedFiles) {}

    private final CodeSnapshots snapshots;
    private final RetrieverFactory retrievers;

    public Evaluator(CodeSnapshots snapshots, RetrieverFactory retrievers) {
        this.snapshots = snapshots;
        this.retrievers = retrievers;
    }

    public Map<Variant, List<Outcome>> run(
            List<BugExample> examples, Map<Integer, String> reports, List<Variant> variants) {
        Map<Variant, List<Outcome>> outcomes = new LinkedHashMap<>();
        variants.forEach(variant -> outcomes.put(variant, new ArrayList<>()));
        for (int i = 0; i < examples.size(); i++) {
            BugExample example = examples.get(i);
            List<CodeChunk> chunks = snapshots.at(example.baseCommit());
            for (Variant variant : variants) {
                Retriever retriever = retrievers.create(variant.method(), chunks, variant.settings());
                outcomes.get(variant).add(measure(example, reports.get(example.issue()), chunks, retriever));
            }
            log.info("{}/{} issue #{}: {} chunks", i + 1, examples.size(), example.issue(), chunks.size());
        }
        return outcomes;
    }

    private static Outcome measure(BugExample example, String report, List<CodeChunk> chunks, Retriever retriever) {
        long started = System.nanoTime();
        List<CodeChunk> found = retriever.search(report, DEPTH).stream().map(Hit::chunk).toList();
        double millis = (System.nanoTime() - started) / 1e6;

        List<String> files = found.stream().map(CodeChunk::path).distinct().toList();
        List<CodeChunk> changedMethods = chunks.stream().filter(example::changed).toList();
        List<CodeChunk> methods = found.stream().filter(chunk -> chunk.kind() == CodeChunk.Kind.METHOD).toList();
        return new Outcome(
                example.issue(),
                example.isNamedIn(report),
                Metrics.recallAt(1, files, example.files()),
                Metrics.recallAt(5, files, example.files()),
                Metrics.recallAt(10, files, example.files()),
                Metrics.reciprocalRank(files, example.files()),
                changedMethods.isEmpty() ? null : Metrics.recallAt(5, methods, changedMethods),
                millis,
                files.subList(0, Math.min(5, files.size())),
                example.files());
    }
}
