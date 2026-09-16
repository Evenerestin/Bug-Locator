package dev.buglocator.search;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EmbeddingCacheTest {
    @TempDir
    Path directory;

    @Test
    void survivesARestartAndAnEntryThatWasCutOff() throws Exception {
        Path file = directory.resolve("vectors.bin");
        try (var cache = new EmbeddingCache(file)) {
            cache.put("first", new float[] {1, 2});
            cache.put("second", new float[] {3, 4});
        }
        byte[] complete = Files.readAllBytes(file);
        Files.write(file, Arrays.copyOf(complete, complete.length - 3));

        try (var cache = new EmbeddingCache(file)) {
            assertThat(cache.get("first")).containsExactly(1, 2);
            assertThat(cache.contains("second")).isFalse();
            cache.put("second", new float[] {5, 6});
        }
        try (var cache = new EmbeddingCache(file)) {
            assertThat(cache.get("second")).containsExactly(5, 6);
        }
    }
}
