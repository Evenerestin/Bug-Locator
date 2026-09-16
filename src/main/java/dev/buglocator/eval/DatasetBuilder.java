package dev.buglocator.eval;

import dev.buglocator.code.GitRepository;
import dev.buglocator.eval.BugExample.Change;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Pairs bug reports with the commits that fixed them. */
public class DatasetBuilder {
    private static final Pattern CLOSES =
            Pattern.compile("\\b(?:closes|fixes|resolves):?\\s+(?:gh-|#)(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern HUNK = Pattern.compile("^@@ -(\\d+)(?:,(\\d+))? \\+");
    private static final int MAX_FILES = 5;
    private static final int MIN_REPORT_LENGTH = 100;

    private final GitRepository repository;

    public DatasetBuilder(GitRepository repository) {
        this.repository = repository;
    }

    public List<BugExample> build(Map<Integer, String> reports, String revision) {
        Map<Integer, List<String>> fixes = new HashMap<>();
        Set<String> severalIssues = new HashSet<>();
        String log = repository.run("log", "--no-merges", "--format=%H%x02%B%x01", revision);
        for (String entry : log.split("\u0001")) {
            String[] parts = entry.strip().split("\u0002", 2);
            if (parts.length < 2) {
                continue;
            }
            Set<Integer> closed = closedIssues(parts[1]);
            closed.forEach(issue -> fixes.computeIfAbsent(issue, i -> new ArrayList<>()).add(parts[0]));
            if (closed.size() > 1) {
                severalIssues.add(parts[0]);
            }
        }
        List<BugExample> examples = new ArrayList<>();
        fixes.forEach((issue, commits) -> {
            // With several commits, or several issues in one commit, it is unclear which change fixed the bug.
            if (commits.size() == 1 && !severalIssues.contains(commits.getFirst())
                    && reports.getOrDefault(issue, "").length() >= MIN_REPORT_LENGTH) {
                var example = example(issue, commits.getFirst());
                if (!example.changes().isEmpty() && example.files().size() <= MAX_FILES) {
                    examples.add(example);
                }
            }
        });
        examples.sort(Comparator.comparing(BugExample::fixedOn).thenComparing(BugExample::issue));
        return examples;
    }

    static Set<Integer> closedIssues(String message) {
        Set<Integer> issues = new HashSet<>();
        var matcher = CLOSES.matcher(message);
        while (matcher.find()) {
            issues.add(Integer.valueOf(matcher.group(1)));
        }
        return issues;
    }

    private BugExample example(int issue, String fix) {
        String base = repository.resolve(fix + "^");
        String date = repository.run("show", "-s", "--format=%cs", fix).strip();
        String diff = repository.run("diff", "--no-ext-diff", "--no-renames", "-U0", base, fix);
        return new BugExample(issue, date, fix, base, parseDiff(diff));
    }

    /** Files that the fix added are skipped, because nothing could find them before the fix. */
    static List<Change> parseDiff(String diff) {
        List<Change> changes = new ArrayList<>();
        String path = null;
        boolean header = false;
        for (String line : diff.split("\n")) {
            if (line.startsWith("diff --git ")) {
                header = true;
                path = null;
            } else if (header && line.startsWith("--- ")) {
                String old = line.startsWith("--- a/") ? line.substring(6).strip() : "";
                path = GitRepository.isMainJava(old) ? old : null;
            } else if (line.startsWith("@@ ")) {
                header = false;
                var hunk = HUNK.matcher(line);
                if (path != null && hunk.find()) {
                    int from = Integer.parseInt(hunk.group(1));
                    int count = hunk.group(2) == null ? 1 : Integer.parseInt(hunk.group(2));
                    // Imports change along with other code and say nothing about the place of a bug, but their
                    // lines are outside every method, so they cannot count as a hit there.
                    changes.add(new Change(path, from, from + Math.max(count, 1) - 1));
                }
            }
        }
        return changes;
    }
}
