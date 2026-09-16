package dev.buglocator.search;

import dev.buglocator.code.CodeChunk;
import dev.langchain4j.model.scoring.ScoringModel;
import java.util.List;
import java.util.function.Supplier;

/** Builds each search method for one snapshot. The application and the evaluation share it. */
public class RetrieverFactory {

    public enum Method { BM25, VECTOR, HYBRID, HYBRID_RERANKED }

    /**
     * @param nameBoost how much more a match in a class or method name counts than one in the code
     * @param vectorWeight from 0 (keywords only) to 1 (vectors only)
     * @param rerankCandidates how many results the reranker reads
     */
    public record Settings(float nameBoost, double vectorWeight, int rerankCandidates) {}

    private final Embedder embedder;
    private final Supplier<ScoringModel> reranker;

    /** @param reranker only called for the method that needs it, because loading the model takes time and memory */
    public RetrieverFactory(Embedder embedder, Supplier<ScoringModel> reranker) {
        this.embedder = embedder;
        this.reranker = reranker;
    }

    public Retriever create(Method method, List<CodeChunk> chunks, Settings settings) {
        return switch (method) {
            case BM25 -> new Bm25Retriever(chunks, settings.nameBoost());
            case VECTOR -> new VectorRetriever(chunks, embedder);
            case HYBRID -> new HybridRetriever(
                    create(Method.BM25, chunks, settings),
                    create(Method.VECTOR, chunks, settings),
                    settings.vectorWeight());
            case HYBRID_RERANKED -> new RerankingRetriever(
                    create(Method.HYBRID, chunks, settings), reranker.get(), settings.rerankCandidates());
        };
    }
}
