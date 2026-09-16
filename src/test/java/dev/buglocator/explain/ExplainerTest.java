package dev.buglocator.explain;

import static org.assertj.core.api.Assertions.assertThat;

import dev.buglocator.code.CodeChunk;
import dev.buglocator.code.CodeChunk.Kind;
import dev.buglocator.code.CodeChunk.Line;
import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ExplainerTest {
    private static final CodeChunk SHOWN = new CodeChunk("a/b/Users.java", "Users.find", Kind.METHOD,
            List.of(new Line(10, "User find() {"), new Line(11, "  return null;"), new Line(13, "}")));

    @Test
    void acceptsOnlyCitationsOfLinesTheModelSaw() {
        assertThat(Citation.check("""
                ok [Users.java:10-11] and [Users.java:13], gap [Users.java:10-13],
                outside [Users.java:200], other file [Orders.java:10], reversed [Users.java:11-10]""", List.of(SHOWN)))
                .extracting(Citation::valid)
                .containsExactly(true, true, false, false, false, false);
    }

    @Test
    void sendsNumberedCodeAndTheConversation() {
        List<ChatMessage> sent = new ArrayList<>();
        var explainer = new Explainer(model("It returns null [Users.java:11].", sent));

        var answer = explainer.ask("NPE in find", List.of(SHOWN),
                List.of(new Explainer.Turn("What is it?", "A finder.")), "Why null?");

        assertThat(answer.citations()).singleElement().returns(true, Citation::valid);
        assertThat(sent).hasSize(4);
        assertThat(sent.getFirst().toString()).contains("NPE in find", "11:   return null;");
    }

    @Test
    void rejectsCitationsOfLinesThatWereCutFromALongMethod() {
        List<Line> lines = new ArrayList<>();
        for (int i = 1; i <= 500; i++) {
            lines.add(new Line(i, "    statement();"));
        }
        var chunk = new CodeChunk("Long.java", "Long.run", Kind.METHOD, lines);

        var answer = new Explainer(model("[Long.java:1] [Long.java:500]", new ArrayList<>())).explain("bug", chunk);

        assertThat(answer.citations()).extracting(Citation::valid).containsExactly(true, false);
    }

    private static ChatModel model(String answer, List<ChatMessage> sent) {
        return new ChatModel() {
            @Override
            public ChatResponse doChat(ChatRequest request) {
                sent.addAll(request.messages());
                return ChatResponse.builder().aiMessage(AiMessage.from(answer)).build();
            }
        };
    }
}
