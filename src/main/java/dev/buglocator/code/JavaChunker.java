package dev.buglocator.code;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.CompactConstructorDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.comments.Comment;
import dev.buglocator.code.CodeChunk.Kind;
import dev.buglocator.code.CodeChunk.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Splits a Java file along its structure, so that a search result is always a whole method or a type outline. */
public class JavaChunker {
    private static final Logger log = LoggerFactory.getLogger(JavaChunker.class);

    public List<CodeChunk> chunk(String path, String source) {
        // JavaParser instances are not thread-safe, and creating one is cheap.
        var parser = new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_21));
        var unit = parser.parse(source).getResult().orElse(null);
        if (unit == null || unit.getTypes().isEmpty()) {
            if (!path.endsWith("package-info.java")) {
                log.warn("No types found in {}", path);
            }
            return List.of();
        }
        List<String> lines = source.lines().toList();
        List<CodeChunk> chunks = new ArrayList<>();
        unit.getTypes().forEach(type -> addType(path, lines, "", type, chunks));
        return chunks;
    }

    private void addType(String path, List<String> lines, String outer, TypeDeclaration<?> type, List<CodeChunk> out) {
        String name = outer.isEmpty() ? type.getNameAsString() : outer + "." + type.getNameAsString();

        // The outline keeps everything that does not get a chunk of its own: Javadoc, declaration, and fields.
        boolean[] covered = new boolean[lines.size() + 2];
        for (BodyDeclaration<?> member : type.getMembers()) {
            if (hasOwnChunk(member)) {
                for (int line = startLine(member); line <= endLine(member); line++) {
                    covered[line] = true;
                }
            }
        }
        List<Line> outline = numbered(lines, startLine(type), endLine(type)).stream()
                .filter(line -> !covered[line.number()] && !line.text().isBlank())
                .toList();
        if (!outline.isEmpty()) { // Empty only when a whole type is written on one line.
            out.add(new CodeChunk(path, name, Kind.TYPE, outline));
        }

        for (BodyDeclaration<?> member : type.getMembers()) {
            if (member instanceof TypeDeclaration<?> nested) {
                addType(path, lines, name, nested, out);
            } else if (hasOwnChunk(member)) {
                out.add(new CodeChunk(path, name + "." + memberName(member), Kind.METHOD,
                        numbered(lines, startLine(member), endLine(member))));
            }
        }
    }

    private static List<Line> numbered(List<String> lines, int from, int to) {
        return IntStream.rangeClosed(from, to).mapToObj(i -> new Line(i, lines.get(i - 1))).toList();
    }

    private static boolean hasOwnChunk(BodyDeclaration<?> member) {
        return member instanceof CallableDeclaration<?>
                || member instanceof CompactConstructorDeclaration
                || member instanceof TypeDeclaration<?>;
    }

    private static String memberName(BodyDeclaration<?> member) {
        return member instanceof CallableDeclaration<?> callable
                ? callable.getNameAsString()
                : ((CompactConstructorDeclaration) member).getNameAsString();
    }

    private static int startLine(Node node) {
        int own = node.getBegin().orElseThrow().line;
        return node.getComment().flatMap(Comment::getBegin).map(begin -> Math.min(begin.line, own)).orElse(own);
    }

    private static int endLine(Node node) {
        return node.getEnd().orElseThrow().line;
    }
}
