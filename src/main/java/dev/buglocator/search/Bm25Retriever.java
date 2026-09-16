package dev.buglocator.search;

import dev.buglocator.code.CodeChunk;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.apache.lucene.analysis.Analyzer;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.document.Document;
import org.apache.lucene.document.Field.Store;
import org.apache.lucene.document.StoredField;
import org.apache.lucene.document.TextField;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexWriter;
import org.apache.lucene.index.IndexWriterConfig;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause.Occur;
import org.apache.lucene.search.BooleanQuery;
import org.apache.lucene.search.BoostQuery;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.TermQuery;
import org.apache.lucene.store.ByteBuffersDirectory;

/** Keyword search with Lucene's BM25 over an in-memory index. */
public class Bm25Retriever implements Retriever {
    private static final String NAME = "name";
    private static final String TEXT = "text";
    private static final String POSITION = "position";
    /** Two clauses per word must stay below Lucene's default limit of 1024 clauses. */
    private static final int MAX_WORDS = 500;

    private final Analyzer analyzer = new CodeAnalyzer();
    private final List<CodeChunk> chunks;
    private final IndexSearcher searcher;
    private final float nameBoost;

    public Bm25Retriever(List<CodeChunk> chunks, float nameBoost) {
        this.chunks = chunks;
        this.nameBoost = nameBoost;
        var directory = new ByteBuffersDirectory();
        try {
            try (var writer = new IndexWriter(directory, new IndexWriterConfig(analyzer))) {
                for (int i = 0; i < chunks.size(); i++) {
                    var document = new Document();
                    document.add(new TextField(NAME, chunks.get(i).name(), Store.NO));
                    document.add(new TextField(TEXT, chunks.get(i).text(), Store.NO));
                    document.add(new StoredField(POSITION, i));
                    writer.addDocument(document);
                }
            }
            searcher = new IndexSearcher(DirectoryReader.open(directory));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<Hit> search(String report, int limit) {
        var query = new BooleanQuery.Builder();
        for (String word : words(report)) {
            query.add(new TermQuery(new Term(TEXT, word)), Occur.SHOULD);
            query.add(new BoostQuery(new TermQuery(new Term(NAME, word)), nameBoost), Occur.SHOULD);
        }
        try {
            List<Hit> hits = new ArrayList<>();
            for (var match : searcher.search(query.build(), limit).scoreDocs) {
                int position = searcher.storedFields().document(match.doc).getField(POSITION).numericValue().intValue();
                hits.add(new Hit(chunks.get(position), match.score));
            }
            return hits;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Set<String> words(String text) throws UncheckedIOException {
        Set<String> words = new LinkedHashSet<>();
        try (var tokens = analyzer.tokenStream(TEXT, text)) {
            var term = tokens.addAttribute(CharTermAttribute.class);
            tokens.reset();
            while (tokens.incrementToken() && words.size() < MAX_WORDS) {
                words.add(term.toString());
            }
            return words;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
