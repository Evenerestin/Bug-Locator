package dev.buglocator;

import dev.buglocator.eval.EvaluationJobs;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BugLocatorApplication {

    /** Without arguments it starts the web application, otherwise it runs the named evaluation job. */
    public static void main(String[] args) throws Exception {
        boolean web = args.length == 0 || args[0].startsWith("--");
        var context = new SpringApplicationBuilder(BugLocatorApplication.class)
                .web(web ? WebApplicationType.SERVLET : WebApplicationType.NONE)
                .run(args);
        if (!web) {
            try (context) {
                context.getBean(EvaluationJobs.class).run(args[0]);
            }
        }
    }
}
