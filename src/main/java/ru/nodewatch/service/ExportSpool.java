package ru.nodewatch.service;

import java.io.IOException;
import java.nio.channels.*;
import java.nio.file.*;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Отдельный каталог с process-lock: удалять crash-остатки можно только без другого владельца. */
@Component
public class ExportSpool implements AutoCloseable {
    private static final String MARKER = "NodeWatch export cache v1";
    private final Path directory;
    private final FileChannel channel;
    private final FileLock lock;
    public ExportSpool(@Value("${nodewatch.export.directory:${java.io.tmpdir}/nodewatch-exports}") String location) throws IOException {
        Path requested = Path.of(location).toAbsolutePath().normalize();
        if (Files.isSymbolicLink(requested)) throw new IOException("Export directory must not be a symlink");
        Files.createDirectories(requested);
        directory = requested.toRealPath();
        Path marker = directory.resolve(".nodewatch-owner");
        if (!Files.exists(marker, LinkOption.NOFOLLOW_LINKS)) {
            try (var entries = Files.list(directory)) {
                if (entries.findAny().isPresent()) throw new IOException("Unowned nonempty export directory");
            }
            Files.writeString(marker, MARKER, StandardOpenOption.CREATE_NEW);
        }
        if (Files.isSymbolicLink(marker) || !Files.readString(marker).equals(MARKER)) throw new IOException("Invalid export owner marker");
        Path lockPath = directory.resolve(".owner.lock");
        if (Files.isSymbolicLink(lockPath)) throw new IOException("Invalid export lock");
        channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        FileLock acquired = null;
        try {
            acquired = channel.tryLock();
            if (acquired == null) throw new IOException("Export directory is already in use");
            lock = acquired;
            try (var files = Files.list(directory)) {
                for (Path file : files.filter(p -> p.getFileName().toString().startsWith("nodewatch-export-")
                        && p.getFileName().toString().endsWith(".csv")).toList()) {
                    if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) Files.delete(file);
                }
            }
        } catch (IOException | OverlappingFileLockException failure) {
            if (acquired != null) acquired.release();
            channel.close();
            throw new IOException("Export cache initialization failed", failure);
        }
    }
    public Path create() throws IOException { return Files.createTempFile(directory, "nodewatch-export-", ".csv"); }
    @Override @PreDestroy
    public void close() throws IOException {
        if (lock.isValid()) lock.release();
        channel.close();
    }
}
