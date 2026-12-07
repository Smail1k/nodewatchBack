package ru.nodewatch.windows;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import com.fasterxml.jackson.databind.*;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

/** Выполняет только фиксированные read-only скрипты; данные настроек не попадают в команду. */
@Component
@Profile("windows-collector")
public class WindowsProbe {
    private final ObjectMapper mapper;
    public WindowsProbe(ObjectMapper mapper) { this.mapper = mapper; }

    public JsonNode metrics() throws Exception { return read("metrics"); }
    public JsonNode services() throws Exception { return read("services"); }

    public JsonNode audit(String channel, long cursor) throws Exception {
        if (!java.util.Set.of("Security", "System", "Application").contains(channel) || cursor < 0) {
            throw new IllegalArgumentException("Invalid audit cursor");
        }
        return read("audit", java.util.Map.of("NODEWATCH_PROBE_CHANNEL", channel,
                "NODEWATCH_PROBE_CURSOR", Long.toString(cursor)));
    }

    private JsonNode read(String kind) throws Exception { return read(kind, java.util.Map.of()); }

    private JsonNode read(String kind, java.util.Map<String, String> parameters) throws Exception {
        String script;
        try (var input = new ClassPathResource("windows/" + kind + ".ps1").getInputStream()) {
            script = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        // EncodedCommand — фиксированный текст ресурса в UTF-16LE, не исполняемые пользовательские значения.
        String command = java.util.Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE));
        String executable = java.nio.file.Path.of(System.getenv("SystemRoot"), "System32",
                "WindowsPowerShell", "v1.0", "powershell.exe").toString();
        var builder = new ProcessBuilder(executable, "-NoProfile", "-NonInteractive",
                "-EncodedCommand", command).redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().putAll(parameters);
        Process process = builder.start();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var output = executor.submit(() -> {
                try (var stream = process.getInputStream()) {
                    byte[] data = stream.readNBytes(1024 * 1024 + 1);
                    if (data.length > 1024 * 1024) throw new IOException("Windows probe output limit exceeded");
                    return data;
                }
            });
            try {
                byte[] json = output.get(8, TimeUnit.SECONDS);
                if (!process.waitFor(1, TimeUnit.SECONDS) || process.exitValue() != 0) {
                    throw new IOException("Windows probe failed");
                }
                return mapper.readTree(json);
            } finally {
                process.destroyForcibly();
                process.getInputStream().close();
                output.cancel(true);
            }
        } finally { process.destroyForcibly(); }
    }
}
