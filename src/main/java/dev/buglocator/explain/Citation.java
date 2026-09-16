package dev.buglocator.explain;

import dev.buglocator.code.CodeChunk;
import dev.buglocator.code.CodeChunk.Line;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * A reference such as {@code [QueryUtils.java:120-130]} in an answer of the language model.
 *
 * @param text exactly as written in the answer
 * @param path the cited file, or null when the citation is not valid
 * @param valid whether the model was really shown all these lines. It says nothing about the claim next to it.
 */
public record Citation(String text, String path, int from, int to, boolean valid) {
    private static final Pattern FORMAT =
            Pattern.compile("\\[(?:[\\w./-]*/)?([\\w$]+\\.java):(\\d{1,6})(?:\\s*[-–]\\s*(\\d{1,6}))?]");

    /** @param shown the code that the model received */
    public static List<Citation> check(String answer, List<CodeChunk> shown) {
        List<Citation> citations = new ArrayList<>();
        var matcher = FORMAT.matcher(answer);
        while (matcher.find()) {
            String file = matcher.group(1);
            int from = Integer.parseInt(matcher.group(2));
            int to = matcher.group(3) == null ? from : Integer.parseInt(matcher.group(3));
            String path = shown.stream()
                    .filter(chunk -> CodeChunk.fileName(chunk.path()).equals(file))
                    .map(CodeChunk::path)
                    .distinct()
                    .filter(candidate -> covers(shown, candidate, from, to))
                    .findFirst()
                    .orElse(null);
            citations.add(new Citation(matcher.group(), path, from, to, path != null));
        }
        return citations;
    }

    private static boolean covers(List<CodeChunk> shown, String path, int from, int to) {
        if (from > to || to - from > 10_000) {
            return false;
        }
        Set<Integer> lines = shown.stream()
                .filter(chunk -> chunk.path().equals(path))
                .flatMap(chunk -> chunk.lines().stream())
                .map(Line::number)
                .collect(Collectors.toSet());
        return IntStream.rangeClosed(from, to).allMatch(lines::contains);
    }
}
