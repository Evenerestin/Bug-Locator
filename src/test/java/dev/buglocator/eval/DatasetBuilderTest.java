package dev.buglocator.eval;

import static org.assertj.core.api.Assertions.assertThat;

import dev.buglocator.eval.BugExample.Change;
import org.junit.jupiter.api.Test;

class DatasetBuilderTest {

    @Test
    void readsIssuesThatACommitCloses() {
        assertThat(DatasetBuilder.closedIssues("Fix sort.\n\nCloses #12\nFixes: gh-7\nSee #99\nOriginal pull request: #13"))
                .containsExactlyInAnyOrder(12, 7);
    }

    @Test
    void readsOldLineNumbersOfChangedProductionCode() {
        String diff = """
                diff --git a/src/main/java/A.java b/src/main/java/A.java
                --- a/src/main/java/A.java
                +++ b/src/main/java/A.java
                @@ -10,3 +10,2 @@ class A {
                --- a comment that looks like a header
                -b
                -c
                +d
                @@ -20 +19 @@
                -e
                +f
                @@ -30,0 +30,2 @@
                +g
                +h
                diff --git a/src/test/java/ATest.java b/src/test/java/ATest.java
                --- a/src/test/java/ATest.java
                +++ b/src/test/java/ATest.java
                @@ -1 +1 @@
                -a
                +b
                diff --git a/src/main/java/New.java b/src/main/java/New.java
                --- /dev/null
                +++ b/src/main/java/New.java
                @@ -0,0 +1 @@
                +class New {}
                """;

        assertThat(DatasetBuilder.parseDiff(diff)).containsExactly(
                new Change("src/main/java/A.java", 10, 12),
                new Change("src/main/java/A.java", 20, 20),
                new Change("src/main/java/A.java", 30, 30));
    }
}
