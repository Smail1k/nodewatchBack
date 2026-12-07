package ru.nodewatch.dto;

import java.io.IOException;
import java.nio.file.*;

public record PreparedExport(Path path, long size, String sha256) implements AutoCloseable {
    @Override
    public void close() throws IOException { Files.deleteIfExists(path); }
}
