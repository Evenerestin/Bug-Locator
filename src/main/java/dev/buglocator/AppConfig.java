package dev.buglocator;

import dev.buglocator.code.CodeSnapshots;
import dev.buglocator.code.GitRepository;
import dev.buglocator.eval.EvaluationJobs;
import dev.buglocator.eval.Evaluator;
import dev.buglocator.eval.IssueStore;
import dev.buglocator.explain.Explainer;
import dev.buglocator.search.Embedder;
import dev.buglocator.search.EmbeddingCache;
import dev.buglocator.search.RetrieverFactory;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.model.ollama.OllamaEmbeddingModel;
import dev.langchain4j.model.scoring.ScoringModel;
import dev.langchain4j.model.scoring.onnx.OnnxScoringModel;
import java.nio.file.Path;
import java.util.function.Supplier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import tools.jackson.databind.json.JsonMapper;

@Configuration
class AppConfig {

    @Bean
    GitRepository gitRepository(AppProperties properties) {
        return new GitRepository(properties.repository().dir());
    }

    @Bean
    CodeSnapshots codeSnapshots(GitRepository repository) {
        return new CodeSnapshots(repository);
    }

    @Bean
    EmbeddingCache embeddingCache(AppProperties properties) {
        String model = properties.ollama().embeddingModel().replaceAll("[^\\w.-]", "_");
        return new EmbeddingCache(properties.dataDir().resolve("embeddings").resolve(model + ".bin"));
    }

    @Bean
    RetrieverFactory retrieverFactory(AppProperties properties, EmbeddingCache cache) {
        var ollama = properties.ollama();
        var model = OllamaEmbeddingModel.builder()
                .baseUrl(ollama.url())
                .modelName(ollama.embeddingModel())
                .timeout(ollama.timeout())
                .build();
        return new RetrieverFactory(new Embedder(model, cache), new Reranker(properties.dataDir()));
    }

    @Bean
    Explainer explainer(AppProperties properties) {
        var ollama = properties.ollama();
        return new Explainer(OllamaChatModel.builder()
                .baseUrl(ollama.url())
                .modelName(ollama.chatModel())
                .temperature(0.0)
                .numCtx(ollama.contextTokens())
                .numPredict(500)
                .think(false)
                .timeout(ollama.timeout())
                .build());
    }

    @Bean
    @Lazy
    EvaluationJobs evaluationJobs(
            GitRepository repository, CodeSnapshots snapshots, RetrieverFactory retrievers,
            AppProperties properties, JsonMapper json) {
        var issues = new IssueStore(
                properties.dataDir().resolve("issues.json"), properties.repository().project(), json);
        return new EvaluationJobs(repository, issues, new Evaluator(snapshots, retrievers), properties, json);
    }

    /** Loads the model on first use. */
    private static class Reranker implements Supplier<ScoringModel> {
        /** The default of 508 would cut off the code whenever a report is long. */
        private static final int MAX_TOKENS = 1536;

        private final Path directory;
        private ScoringModel model;

        Reranker(Path dataDir) {
            directory = dataDir.resolve("reranker");
        }

        @Override
        public synchronized ScoringModel get() {
            if (model == null) {
                model = new OnnxScoringModel(
                        directory.resolve("model.onnx").toString(), directory.resolve("tokenizer.json").toString(),
                        MAX_TOKENS);
            }
            return model;
        }
    }
}
