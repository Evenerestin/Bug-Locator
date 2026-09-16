package dev.buglocator.eval;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Titles and descriptions of closed bug reports. They stay in a local file, because their authors own the text. */
public class IssueStore {
    private static final int PAGE_SIZE = 100;

    private final Path file;
    private final String project;
    private final JsonMapper json;

    /** @param project for example {@code spring-projects/spring-data-jpa} */
    public IssueStore(Path file, String project, JsonMapper json) {
        this.file = file;
        this.project = project;
        this.json = json;
    }

    /** Issue number to report text. Comments are left out, because they often discuss the solution. */
    public Map<Integer, String> load() throws IOException, InterruptedException {
        if (!Files.exists(file)) {
            Files.createDirectories(file.toAbsolutePath().getParent());
            json.writeValue(file.toFile(), download());
        }
        return json.readValue(file.toFile(), new TypeReference<TreeMap<Integer, String>>() {});
    }

    private Map<Integer, String> download() throws IOException, InterruptedException {
        Map<Integer, String> reports = new TreeMap<>();
        try (var http = HttpClient.newHttpClient()) {
            for (int page = 1; ; page++) {
                var request = HttpRequest.newBuilder(URI.create("https://api.github.com/repos/" + project
                        + "/issues?labels=type:%20bug&state=closed&per_page=" + PAGE_SIZE + "&page=" + page)).build();
                var response = http.send(request, BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    throw new IOException("GitHub answered " + response.statusCode() + ": " + response.body());
                }
                JsonNode issues = json.readTree(response.body());
                for (JsonNode issue : issues) {
                    if (!issue.has("pull_request")) {
                        reports.put(issue.get("number").asInt(),
                                issue.get("title").asString("") + "\n\n" + issue.get("body").asString(""));
                    }
                }
                if (issues.size() < PAGE_SIZE) {
                    return reports;
                }
            }
        }
    }
}
