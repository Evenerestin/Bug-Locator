package dev.buglocator.code;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads any commit of a local clone through the git command, without touching its working tree. */
public class GitRepository {

    /** @param blob git's hash of the content, the same in every commit where the file did not change */
    public record FileVersion(String path, String blob) {}

    private final Path directory;

    public GitRepository(Path directory) {
        this.directory = directory;
    }

    public String resolve(String revision) {
        return run("rev-parse", "--verify", "--end-of-options", revision + "^{commit}").strip();
    }

    /** Production Java files of a commit. Tests are left out: a bug is fixed in the code they check. */
    public List<FileVersion> mainJavaFiles(String commit) {
        List<FileVersion> files = new ArrayList<>();
        for (String entry : run("ls-tree", "-r", "-z", commit).split("\0")) {
            int tab = entry.indexOf('\t');
            if (tab > 0 && isMainJava(entry.substring(tab + 1))) {
                files.add(new FileVersion(entry.substring(tab + 1), entry.substring(0, tab).split(" ")[2]));
            }
        }
        return files;
    }

    public static boolean isMainJava(String path) {
        return (path.startsWith("src/main/java/") || path.contains("/src/main/java/"))
                && path.endsWith(".java")
                && !path.endsWith("package-info.java");
    }

    /** Reads many blobs through one git process, which is much faster than one process per file. */
    public Map<String, String> readBlobs(List<String> blobs) {
        Map<String, String> contents = new LinkedHashMap<>();
        if (blobs.isEmpty()) {
            return contents;
        }
        try {
            Process process = start("cat-file", "--batch");
            Thread.ofVirtual().start(() -> {
                try (var in = process.getOutputStream()) {
                    in.write((String.join("\n", blobs) + "\n").getBytes(StandardCharsets.US_ASCII));
                } catch (IOException e) {
                    process.destroy(); // The reader below then fails with a clear message.
                }
            });
            try (var out = new BufferedInputStream(process.getInputStream())) {
                for (String blob : blobs) {
                    String[] header = readLine(out).split(" ");
                    if (header.length != 3) {
                        throw new IOException("git cannot read blob " + blob);
                    }
                    int size = Integer.parseInt(header[2]);
                    byte[] content = out.readNBytes(size);
                    if (content.length != size) {
                        throw new IOException("git output ended early at blob " + blob);
                    }
                    out.read(); // The line break after each blob.
                    contents.put(blob, new String(content, StandardCharsets.UTF_8));
                }
            }
            return contents;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public String run(String... arguments) {
        try {
            Process process = start(arguments);
            process.getOutputStream().close();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            if (process.waitFor() != 0) {
                throw new IllegalStateException("git " + String.join(" ", arguments) + " failed in " + directory);
            }
            return output;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private Process start(String... arguments) throws IOException {
        List<String> command = new ArrayList<>(List.of("git", "-c", "core.quotepath=off"));
        command.addAll(List.of(arguments));
        return new ProcessBuilder(command)
                .directory(directory.toFile())
                .redirectError(ProcessBuilder.Redirect.INHERIT)
                .start();
    }

    private static String readLine(InputStream in) throws IOException {
        var line = new ByteArrayOutputStream();
        for (int b = in.read(); b != '\n'; b = in.read()) {
            if (b < 0) {
                throw new IOException("git output ended early");
            }
            line.write(b);
        }
        return line.toString(StandardCharsets.UTF_8);
    }
}
