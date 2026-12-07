package ru.nodewatch.service;

import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ExportSpoolTest {
    @TempDir Path directory;
    @Test
    void staleFilesAreRemovedOnlyAfterPreviousOwnerReleasedLock() throws Exception {
        Path leftover;
        try (var spool = new ExportSpool(directory.toString())) {
            leftover = spool.create();
            Files.writeString(leftover, "fixture");
            assertThrows(java.io.IOException.class, () -> new ExportSpool(directory.toString()));
            assertTrue(Files.exists(leftover));
        }
        try (var restarted = new ExportSpool(directory.toString())) {
            assertFalse(Files.exists(leftover));
        }
    }
    @Test
    void unrelatedDirectoryIsNotCleaned() throws Exception {
        Path data = directory.resolve("keep-me.txt");
        Files.writeString(data, "fixture");
        assertThrows(java.io.IOException.class, () -> new ExportSpool(directory.toString()));
        assertTrue(Files.exists(data));
    }
}
