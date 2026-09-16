package dev.buglocator.web;

import dev.buglocator.AppProperties;
import dev.buglocator.code.CodeSnapshots;
import dev.buglocator.code.GitRepository;
import dev.buglocator.search.RetrieverFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

/** Builds the index after startup, so that the page can already show what is going on. */
@Service
@ConditionalOnWebApplication
public class IndexService {
    private static final Logger log = LoggerFactory.getLogger(IndexService.class);

    /** Thrown while there is nothing to search yet. */
    public static class NotReadyException extends RuntimeException {
        NotReadyException(String message) {
            super(message);
        }
    }

    private final GitRepository repository;
    private final CodeSnapshots snapshots;
    private final RetrieverFactory retrievers;
    private final AppProperties properties;
    private volatile CodeIndex index;
    private volatile String problem;

    public IndexService(
            GitRepository repository, CodeSnapshots snapshots, RetrieverFactory retrievers, AppProperties properties) {
        this.repository = repository;
        this.snapshots = snapshots;
        this.retrievers = retrievers;
        this.properties = properties;
    }

    @EventListener(ApplicationReadyEvent.class)
    void buildInBackground() {
        Thread.ofVirtual().name("index").start(() -> {
            try {
                String commit = repository.resolve(properties.repository().revision());
                var chunks = snapshots.at(commit);
                var search = properties.search();
                index = new CodeIndex(commit, chunks, retrievers.create(search.method(), chunks, search.settings()));
                log.info("Ready to search {} places in the code", chunks.size());
            } catch (RuntimeException e) {
                log.error("Cannot build the index", e);
                problem = "The code could not be indexed. Check that Ollama is running and that the repository was "
                        + "downloaded, then restart the application.";
            }
        });
    }

    public boolean isReady() {
        return index != null;
    }

    /** What went wrong, or null. */
    public String problem() {
        return problem;
    }

    public CodeIndex index() {
        CodeIndex current = index;
        if (current == null) {
            throw new NotReadyException(problem != null ? problem : "The code is still being indexed.");
        }
        return current;
    }
}
