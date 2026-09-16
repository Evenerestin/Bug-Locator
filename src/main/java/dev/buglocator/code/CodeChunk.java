package dev.buglocator.code;

import java.util.List;
import java.util.stream.Collectors;

/**
 * One searchable piece of source code: a method, a constructor, or the outline of a type.
 *
 * @param path file path inside the repository, with forward slashes
 * @param name for example {@code QueryUtils.applySorting}, or {@code QueryUtils} for the outline
 * @param lines in file order; an outline leaves out the lines that belong to other chunks
 */
public record CodeChunk(String path, String name, Kind kind, List<Line> lines) {

    public enum Kind { TYPE, METHOD }

    /** @param number position in the file, counted from 1 */
    public record Line(int number, String text) {}

    public String id() {
        return path + ":" + startLine() + "-" + endLine();
    }

    public int startLine() {
        return lines.getFirst().number();
    }

    public int endLine() {
        return lines.getLast().number();
    }

    public String text() {
        return lines.stream().map(Line::text).collect(Collectors.joining("\n"));
    }

    public static String fileName(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
