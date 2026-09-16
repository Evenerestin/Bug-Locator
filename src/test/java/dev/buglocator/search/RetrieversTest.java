package dev.buglocator.search;

import static org.assertj.core.api.Assertions.assertThat;

import dev.buglocator.code.CodeChunk;
import dev.buglocator.code.CodeChunk.Kind;
import dev.buglocator.code.CodeChunk.Line;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.output.Response;
import dev.langchain4j.model.scoring.ScoringModel;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class RetrieversTest {
    private static final CodeChunk SORT = chunk("QueryUtils.applySorting", "String applySorting(Sort sort) {}");
    private static final CodeChunk COUNT = chunk("QueryUtils.createCountQuery", "String createCountQuery() {}");
    private static final CodeChunk DELETE = chunk("Repository.deleteAll", "void deleteAll() { em.remove(entity); }");

    @Test
    void keywordSearchMatchesWordsInsideIdentifiers() {
        var search = new Bm25Retriever(List.of(SORT, COUNT, DELETE), 1);

        assertThat(names(search.search("Wrong count when I use a custom query", 3))).startsWith(COUNT.name());
        assertThat(names(search.search("removing entities fails", 3))).containsExactly(DELETE.name());
    }

    @Test
    void keywordSearchAcceptsVeryLongReportsAndReportsWithoutWords() {
        var search = new Bm25Retriever(List.of(SORT, COUNT), 1);
        var report = new StringBuilder("sort ");
        for (int i = 0; i < 5000; i++) {
            report.append("frame").append((char) ('a' + i % 26)).append(i).append(' ');
        }

        assertThat(names(search.search(report.toString(), 3))).containsExactly(SORT.name());
        assertThat(search.search("??? !!!", 3)).isEmpty();
    }

    @Test
    void hybridPrefersWhatBothSearchesFind() {
        var hybrid = new HybridRetriever(fixed(SORT, COUNT), fixed(DELETE, COUNT), 0.5);

        assertThat(names(hybrid.search("", 3))).startsWith(COUNT.name());
    }

    @Test
    void hybridWeightMovesTheResultTowardsOneSearch() {
        assertThat(names(new HybridRetriever(fixed(SORT), fixed(DELETE), 0.9).search("", 2)))
                .containsExactly(DELETE.name(), SORT.name());
        assertThat(names(new HybridRetriever(fixed(SORT), fixed(DELETE), 0.1).search("", 2)))
                .containsExactly(SORT.name(), DELETE.name());
    }

    @Test
    void rerankerOnlyReordersTheCandidatesAndKeepsTheRest() {
        ScoringModel prefersCount = new ScoringModel() {
            @Override
            public Response<List<Double>> scoreAll(List<TextSegment> segments, String query) {
                return Response.from(segments.stream()
                        .map(segment -> segment.text().contains("Count") ? 1.0 : 0.0).toList());
            }
        };
        var search = new RerankingRetriever(fixed(SORT, COUNT, DELETE), prefersCount, 2);

        assertThat(names(search.search("", 3))).containsExactly(COUNT.name(), SORT.name(), DELETE.name());
    }

    private static Retriever fixed(CodeChunk... chunks) {
        return (report, limit) -> Arrays.stream(chunks).map(chunk -> new Hit(chunk, 1)).toList();
    }

    private static List<String> names(List<Hit> hits) {
        return hits.stream().map(hit -> hit.chunk().name()).toList();
    }

    private static CodeChunk chunk(String name, String text) {
        return new CodeChunk("src/main/java/" + name + ".java", name, Kind.METHOD, List.of(new Line(1, text)));
    }
}
