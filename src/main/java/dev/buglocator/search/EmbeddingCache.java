package dev.buglocator.search;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** An append-only file of vectors, keyed by a hash of the exact text that was embedded. */
public class EmbeddingCache implements AutoCloseable {
    private final Map<String, float[]> vectors = new ConcurrentHashMap<>();
    private final DataOutputStream file;

    /** @param path one file per model, because vectors of different models cannot be compared */
    public EmbeddingCache(Path path) {
        try {
            Files.createDirectories(path.toAbsolutePath().getParent());
            if (Files.exists(path)) {
                long valid = load(path);
                try (var channel = Files.newByteChannel(path, StandardOpenOption.WRITE)) {
                    channel.truncate(valid); // Drops an entry that was cut off when the program was stopped.
                }
            }
            file = new DataOutputStream(new BufferedOutputStream(
                    Files.newOutputStream(path, StandardOpenOption.CREATE, StandardOpenOption.APPEND)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public boolean contains(String text) {
        return vectors.containsKey(key(text));
    }

    public float[] get(String text) {
        return vectors.get(key(text));
    }

    public synchronized void put(String text, float[] vector) {
        String key = key(text);
        if (vectors.putIfAbsent(key, vector) != null) {
            return;
        }
        try {
            file.write(HexFormat.of().parseHex(key));
            file.writeInt(vector.length);
            for (float v : vector) {
                file.writeFloat(v);
            }
            file.flush();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public synchronized void close() throws IOException {
        file.close();
    }

    private long load(Path path) throws IOException {
        long valid = 0;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(path)))) {
            while (true) {
                byte[] key = new byte[32];
                in.readFully(key);
                float[] vector = new float[in.readInt()];
                for (int i = 0; i < vector.length; i++) {
                    vector[i] = in.readFloat();
                }
                vectors.put(HexFormat.of().formatHex(key), vector);
                valid += 32 + Integer.BYTES + (long) vector.length * Float.BYTES;
            }
        } catch (EOFException end) {
            return valid;
        }
    }

    private static String key(String text) {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(sha.digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
