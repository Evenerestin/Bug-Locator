package dev.buglocator.web;

import dev.buglocator.AppProperties;
import dev.buglocator.explain.Explainer;
import dev.buglocator.explain.Explainer.Answer;
import dev.buglocator.explain.Explainer.Turn;
import dev.buglocator.code.CodeChunk;
import dev.buglocator.web.IndexService.NotReadyException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.NoSuchElementException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnWebApplication
@RequestMapping("/api")
class LocatorController {
    private static final Logger log = LoggerFactory.getLogger(LocatorController.class);
    private static final int FILES = 5;
    private static final int PLACES_PER_FILE = 3;
    /** Real reports with stack traces reach 60,000 characters. */
    private static final int MAX_REPORT = 100_000;

    record Status(boolean ready, String problem, String project, String commit, Integer places) {}

    record LocateRequest(@NotBlank @Size(max = MAX_REPORT) String report) {}

    record Place(String id, String name, CodeChunk.Kind kind, int startLine, int endLine, List<CodeChunk.Line> lines) {}

    record FileView(String path, List<Place> places) {}

    record ExplainRequest(@NotBlank @Size(max = MAX_REPORT) String report, @NotBlank String place) {}

    record PastTurn(@NotBlank @Size(max = 1000) String question, @NotBlank @Size(max = 4000) String answer) {}

    record ChatRequest(
            @NotBlank @Size(max = MAX_REPORT) String report,
            @NotEmpty @Size(max = FILES) List<@NotBlank String> places,
            @NotNull @Size(max = 3) List<@Valid PastTurn> history,
            @NotBlank @Size(max = 1000) String question) {}

    private final IndexService indexes;
    private final Explainer explainer;
    private final AppProperties properties;

    LocatorController(IndexService indexes, Explainer explainer, AppProperties properties) {
        this.indexes = indexes;
        this.explainer = explainer;
        this.properties = properties;
    }

    @GetMapping("/status")
    Status status() {
        String project = properties.repository().project();
        if (!indexes.isReady()) {
            return new Status(false, indexes.problem(), project, null, null);
        }
        CodeIndex index = indexes.index();
        return new Status(true, null, project, index.commit(), index.size());
    }

    @PostMapping("/locate")
    List<FileView> locate(@Valid @RequestBody LocateRequest request) {
        return indexes.index().locate(request.report(), FILES, PLACES_PER_FILE).stream()
                .map(file -> new FileView(file.path(), file.places().stream().map(LocatorController::view).toList()))
                .toList();
    }

    @PostMapping("/explain")
    Answer explain(@Valid @RequestBody ExplainRequest request) {
        return explainer.explain(request.report(), indexes.index().chunk(request.place()));
    }

    @PostMapping("/chat")
    Answer chat(@Valid @RequestBody ChatRequest request) {
        CodeIndex index = indexes.index();
        return explainer.ask(
                request.report(),
                request.places().stream().map(index::chunk).toList(),
                request.history().stream().map(turn -> new Turn(turn.question(), turn.answer())).toList(),
                request.question());
    }

    @ExceptionHandler
    ProblemDetail notReady(NotReadyException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, e.getMessage());
    }

    @ExceptionHandler
    ProblemDetail unknownPlace(NoSuchElementException e) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.getMessage());
    }

    /** LangChain4j reports every problem with Ollama as one of its own runtime exceptions. */
    @ExceptionHandler
    ProblemDetail modelFailed(dev.langchain4j.exception.LangChain4jException e) {
        log.warn("The language model did not answer", e);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY, "The local model did not answer. Check that Ollama is running.");
    }

    private static Place view(CodeChunk chunk) {
        return new Place(chunk.id(), chunk.name(), chunk.kind(), chunk.startLine(), chunk.endLine(), chunk.lines());
    }
}
