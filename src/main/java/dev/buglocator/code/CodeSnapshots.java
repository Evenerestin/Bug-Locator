package dev.buglocator.code;

import dev.buglocator.code.GitRepository.FileVersion;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Chunks of the whole code base at a commit. Files that did not change between commits are parsed once. */
public class CodeSnapshots {
    private final GitRepository repository;
    private final JavaChunker chunker = new JavaChunker();
    private final Map<FileVersion, List<CodeChunk>> parsed = new ConcurrentHashMap<>();

    public CodeSnapshots(GitRepository repository) {
        this.repository = repository;
    }

    public List<CodeChunk> at(String commit) {
        List<FileVersion> files = repository.mainJavaFiles(commit);
        List<FileVersion> missing = files.stream().filter(file -> !parsed.containsKey(file)).toList();
        Map<String, String> sources =
                repository.readBlobs(missing.stream().map(FileVersion::blob).distinct().toList());
        missing.parallelStream()
                .forEach(file -> parsed.put(file, chunker.chunk(file.path(), sources.get(file.blob()))));
        return files.stream().flatMap(file -> parsed.get(file).stream()).toList();
    }
}
