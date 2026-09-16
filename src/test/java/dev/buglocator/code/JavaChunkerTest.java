package dev.buglocator.code;

import static org.assertj.core.api.Assertions.assertThat;

import dev.buglocator.code.CodeChunk.Kind;
import dev.buglocator.code.CodeChunk.Line;
import org.junit.jupiter.api.Test;

class JavaChunkerTest {
    private static final String SOURCE = """
            package demo;

            /** Finds users. */
            class Users {
                private int limit;

                /** By name. */
                User find(String name) {
                    return null;
                }

                User find(int id) { return null; }

                record Page(int size) {
                    Page {
                        check(size);
                    }
                }
            }
            """;

    private final JavaChunker chunker = new JavaChunker();

    @Test
    void makesOneChunkPerMethodAndType() {
        assertThat(chunker.chunk("Users.java", SOURCE))
                .extracting(CodeChunk::name, CodeChunk::kind, CodeChunk::startLine, CodeChunk::endLine)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("Users", Kind.TYPE, 3, 19),
                        org.assertj.core.groups.Tuple.tuple("Users.find", Kind.METHOD, 7, 10),
                        org.assertj.core.groups.Tuple.tuple("Users.find", Kind.METHOD, 12, 12),
                        org.assertj.core.groups.Tuple.tuple("Users.Page", Kind.TYPE, 14, 18),
                        org.assertj.core.groups.Tuple.tuple("Users.Page.Page", Kind.METHOD, 15, 17));
    }

    @Test
    void outlineKeepsFieldsAndRealLineNumbersButNoMethods() {
        CodeChunk outline = chunker.chunk("Users.java", SOURCE).getFirst();

        assertThat(outline.lines()).contains(new Line(5, "    private int limit;"));
        assertThat(outline.text()).contains("Finds users").doesNotContain("find(", "record Page");
    }

    @Test
    void returnsNothingForAFileWithoutTypes() {
        assertThat(chunker.chunk("package-info.java", "package demo;")).isEmpty();
    }
}
