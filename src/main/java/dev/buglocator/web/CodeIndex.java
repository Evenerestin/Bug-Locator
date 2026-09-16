package dev.buglocator.web;

import dev.buglocator.code.CodeChunk;
import dev.buglocator.search.Hit;
import dev.buglocator.search.Retriever;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.stream.Collectors;

/** One commit of the repository, ready to be searched. */
public class CodeIndex {
    /** Deep enough to find five different files even when many methods of one file match. */
    private static final int DEPTH = 300;

    /** @param places the best matching methods and types of the file, best first */
    public record FileResult(String path, List<CodeChunk> places) {}

    private final String commit;
    private final Map<String, CodeChunk> chunks;
    private final Retriever retriever;

    public CodeIndex(String commit, List<CodeChunk> chunks, Retriever retriever) {
        this.commit = commit;
        this.chunks = chunks.stream().collect(Collectors.toMap(CodeChunk::id, Function.identity(), (a, b) -> a));
        this.retriever = retriever;
    }

    public String commit() {
        return commit;
    }

    public int size() {
        return chunks.size();
    }

    /** Files in the order of their best place, which is also how the evaluation ranks them. */
    public List<FileResult> locate(String report, int files, int placesPerFile) {
        Map<String, List<CodeChunk>> byFile = new LinkedHashMap<>();
        for (Hit hit : retriever.search(report, DEPTH)) {
            var places = byFile.computeIfAbsent(hit.chunk().path(), path -> new ArrayList<>());
            if (places.size() < placesPerFile) {
                places.add(hit.chunk());
            }
        }
        return byFile.entrySet().stream()
                .limit(files)
                .map(entry -> new FileResult(entry.getKey(), entry.getValue()))
                .toList();
    }

    public CodeChunk chunk(String id) {
        CodeChunk chunk = chunks.get(id);
        if (chunk == null) {
            throw new NoSuchElementException("Unknown place in the code: " + id);
        }
        return chunk;
    }
}
