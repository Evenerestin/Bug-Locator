package dev.buglocator;

import dev.buglocator.search.RetrieverFactory.Method;
import dev.buglocator.search.RetrieverFactory.Settings;
import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("bug-locator")
public record AppProperties(Path dataDir, Repository repository, Search search, Ollama ollama) {

    /**
     * @param project owner and name on GitHub
     * @param revision commit, tag or branch that the application searches
     */
    public record Repository(Path dir, String project, String revision) {}

    public record Search(Method method, Settings settings) {}

    public record Ollama(String url, String chatModel, String embeddingModel, int contextTokens, Duration timeout) {}
}
