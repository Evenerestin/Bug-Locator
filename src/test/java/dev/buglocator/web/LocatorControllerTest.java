package dev.buglocator.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import dev.buglocator.AppProperties;
import dev.buglocator.code.CodeChunk;
import dev.buglocator.code.CodeChunk.Kind;
import dev.buglocator.code.CodeChunk.Line;
import dev.buglocator.explain.Explainer;
import dev.buglocator.search.Hit;
import dev.langchain4j.exception.LangChain4jException;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class LocatorControllerTest {
    private final IndexService indexes = mock(IndexService.class);
    private final Explainer explainer = mock(Explainer.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var properties = new AppProperties(null, new AppProperties.Repository(null, "owner/name", "main"), null, null);
        mvc = MockMvcBuilders.standaloneSetup(new LocatorController(indexes, explainer, properties)).build();
        CodeChunk a1 = chunk("A.java", 1);
        CodeChunk b = chunk("B.java", 1);
        CodeChunk a2 = chunk("A.java", 5);
        when(indexes.index()).thenReturn(new CodeIndex("abc", List.of(a1, a2, b),
                (report, limit) -> List.of(new Hit(a1, 3), new Hit(b, 2), new Hit(a2, 1))));
    }

    @Test
    void groupsPlacesByFileInTheOrderOfTheBestPlace() throws Exception {
        mvc.perform(json("/api/locate", "{\"report\": \"It fails\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].path").value("A.java"))
                .andExpect(jsonPath("$[0].places.length()").value(2))
                .andExpect(jsonPath("$[1].places[0].lines[0].number").value(1));
    }

    @Test
    void acceptsAReportWithALongStackTrace() throws Exception {
        mvc.perform(json("/api/locate", "{\"report\": \"" + "at a.b.C ".repeat(7000) + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void rejectsAnEmptyReport() throws Exception {
        mvc.perform(json("/api/locate", "{\"report\": \" \"}")).andExpect(status().isBadRequest());
    }

    @Test
    void saysWhenThePlaceIsUnknown() throws Exception {
        mvc.perform(json("/api/explain", "{\"report\": \"x\", \"place\": \"C.java:1-1\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void saysWhenTheIndexIsNotReady() throws Exception {
        when(indexes.index()).thenThrow(new IndexService.NotReadyException("wait"));
        mvc.perform(json("/api/locate", "{\"report\": \"x\"}")).andExpect(status().isServiceUnavailable());
    }

    @Test
    void saysWhenTheModelDoesNotAnswer() throws Exception {
        when(explainer.explain(any(), any())).thenThrow(new LangChain4jException("down"));
        mvc.perform(json("/api/explain", "{\"report\": \"x\", \"place\": \"A.java:1-1\"}"))
                .andExpect(status().isBadGateway());
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static CodeChunk chunk(String path, int line) {
        return new CodeChunk(path, path + line, Kind.METHOD, List.of(new Line(line, "code")));
    }
}
