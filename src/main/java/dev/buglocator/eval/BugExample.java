package dev.buglocator.eval;

import com.fasterxml.jackson.annotation.JsonIgnore;
import dev.buglocator.code.CodeChunk;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A real bug report together with the code that its fix changed.
 *
 * @param baseCommit the parent of the fix, so the code still contains the bug
 * @param changes changed lines, numbered as in {@code baseCommit}
 */
public record BugExample(int issue, String fixedOn, String fixCommit, String baseCommit, List<Change> changes) {

    public record Change(String path, int from, int to) {}

    @JsonIgnore
    public List<String> files() {
        return changes.stream().map(Change::path).distinct().toList();
    }

    public boolean changed(CodeChunk chunk) {
        return chunk.kind() == CodeChunk.Kind.METHOD && changes.stream().anyMatch(change ->
                change.path().equals(chunk.path())
                        && change.from() <= chunk.endLine() && change.to() >= chunk.startLine());
    }

    /** Such reports are easier: a plain text search for the class name already finds the file. */
    public boolean isNamedIn(String report) {
        return files().stream().anyMatch(path -> {
            String type = CodeChunk.fileName(path).replace(".java", "");
            return Pattern.compile("\\b" + Pattern.quote(type) + "\\b").matcher(report).find();
        });
    }
}
