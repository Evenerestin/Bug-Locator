package dev.buglocator.search;

import java.util.List;

/** Finds code for a bug report in one snapshot of the repository. Results are ordered from best to worst. */
@FunctionalInterface
public interface Retriever {
    List<Hit> search(String report, int limit);
}
