package dev.buglocator.eval;

import dev.buglocator.AppProperties;
import dev.buglocator.code.GitRepository;
import dev.buglocator.eval.Evaluator.Variant;
import dev.buglocator.search.RetrieverFactory.Method;
import dev.buglocator.search.RetrieverFactory.Settings;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** The command line jobs: {@code dataset}, {@code tune} and {@code evaluate}. */
public class EvaluationJobs {
    private static final Path DIRECTORY = Path.of("eval");
    private static final Path EXAMPLES = DIRECTORY.resolve("examples.json");
    /** Settings are chosen on bugs fixed before this day. Final results only use bugs fixed later. */
    private static final String FIRST_TEST_DAY = "2025-01-01";

    private final GitRepository repository;
    private final IssueStore issues;
    private final Evaluator evaluator;
    private final AppProperties properties;
    private final JsonMapper json;

    public EvaluationJobs(
            GitRepository repository, IssueStore issues, Evaluator evaluator, AppProperties properties, JsonMapper json) {
        this.repository = repository;
        this.issues = issues;
        this.evaluator = evaluator;
        this.properties = properties;
        this.json = json;
    }

    public void run(String job) throws IOException, InterruptedException {
        switch (job) {
            case "dataset" -> buildDataset();
            case "tune" -> tune();
            case "evaluate" -> evaluate();
            default -> throw new IllegalArgumentException("Unknown job " + job + ", use dataset, tune or evaluate");
        }
    }

    private void buildDataset() throws IOException, InterruptedException {
        var examples = new DatasetBuilder(repository).build(issues.load(), properties.repository().revision());
        Files.createDirectories(DIRECTORY);
        json.writerWithDefaultPrettyPrinter().writeValue(EXAMPLES.toFile(), examples);
        System.out.printf("%d examples, %d of them for the final test%n",
                examples.size(), examples.stream().filter(EvaluationJobs::isTest).count());
    }

    private void tune() throws IOException, InterruptedException {
        List<Variant> variants = new ArrayList<>();
        for (float boost : new float[] {0, 1, 2, 4}) {
            variants.add(new Variant("BM25, name boost " + boost, Method.BM25, new Settings(boost, 0, 0)));
        }
        variants.add(new Variant("Embeddings", Method.VECTOR, new Settings(0, 1, 0)));
        for (float boost : new float[] {1, 2}) {
            for (double weight : new double[] {0.3, 0.5, 0.7}) {
                variants.add(new Variant("Hybrid, name boost " + boost + ", vector weight " + weight,
                        Method.HYBRID, new Settings(boost, weight, 0)));
            }
        }
        var chosen = properties.search().settings();
        for (int candidates : new int[] {10, 30}) {
            variants.add(new Variant("Hybrid, reranked top " + candidates, Method.HYBRID_RERANKED,
                    new Settings(chosen.nameBoost(), chosen.vectorWeight(), candidates)));
        }
        report("tuning", false, variants);
    }

    private void evaluate() throws IOException, InterruptedException {
        var settings = properties.search().settings();
        report("results", true, List.of(
                new Variant("BM25", Method.BM25, settings),
                new Variant("Embeddings", Method.VECTOR, settings),
                new Variant("Hybrid", Method.HYBRID, settings),
                new Variant("Hybrid + reranker", Method.HYBRID_RERANKED, settings)));
    }

    private void report(String name, boolean test, List<Variant> variants) throws IOException, InterruptedException {
        List<BugExample> examples = json.readValue(EXAMPLES.toFile(), new TypeReference<List<BugExample>>() {})
                .stream().filter(example -> isTest(example) == test).toList();
        var results = evaluator.run(examples, issues.load(), variants);
        String heading = test ? "# Final results\n\n" : "# Tuning\n\n" + examples.size() + " bugs fixed from "
                + examples.getFirst().fixedOn() + " to " + examples.getLast().fixedOn() + ".\n\n";
        String text = heading + Report.table(results) + "\n" + Report.differences(results);
        Files.writeString(DIRECTORY.resolve(name + ".md"), text.replace("\r\n", "\n"));
        json.writerWithDefaultPrettyPrinter().writeValue(DIRECTORY.resolve(name + ".json").toFile(),
                results.entrySet().stream().collect(Collectors.toMap(
                        entry -> entry.getKey().name(), entry -> entry.getValue(), (a, b) -> a,
                        java.util.LinkedHashMap::new)));
        System.out.println(text);
    }

    private static boolean isTest(BugExample example) {
        return example.fixedOn().compareTo(FIRST_TEST_DAY) >= 0;
    }
}
