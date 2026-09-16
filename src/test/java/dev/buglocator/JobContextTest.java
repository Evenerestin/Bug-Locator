package dev.buglocator;

import static org.assertj.core.api.Assertions.assertThat;

import dev.buglocator.eval.EvaluationJobs;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;

/** The evaluation jobs start without a web server, Ollama, or a downloaded repository. */
class JobContextTest {

    @Test
    void startsWithoutTheWebApplication(@TempDir Path data) {
        try (var context = new SpringApplicationBuilder(BugLocatorApplication.class)
                .web(WebApplicationType.NONE)
                .run("--bug-locator.data-dir=" + data)) {
            assertThat(context.getBean(EvaluationJobs.class)).isNotNull();
        }
    }
}
