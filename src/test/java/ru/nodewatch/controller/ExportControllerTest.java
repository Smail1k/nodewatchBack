package ru.nodewatch.controller;

import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.nodewatch.config.*;
import ru.nodewatch.dto.PreparedExport;
import ru.nodewatch.service.CsvExportService;
import ru.nodewatch.web.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ExportController.class)
@Import({SecurityConfiguration.class, ApiErrors.class, ApiExceptionHandler.class, ExportQueryAdvice.class, ExportWebConfiguration.class})
class ExportControllerTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private CsvExportService exports;
    @MockitoBean private OpaqueTokenIntrospector introspector;
    private static final String PERIOD = "?from=2026-12-01T00:00:00Z&to=2026-12-02T00:00:00Z";

    @Test
    @WithMockUser(roles = "ADMIN")
    void transferIncludesExactSizeHashAndDeletesPreparedFile() throws Exception {
        var path = Files.createTempFile("nodewatch-test-", ".csv");
        byte[] data = "\ufeff\"header\"\r\n".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        Files.write(path, data);
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        when(exports.metrics(any())).thenReturn(new PreparedExport(path, data.length, hash));
        try {
            var result = mvc.perform(get("/api/v1/metrics/export" + PERIOD))
                    .andExpect(request().asyncStarted()).andReturn();
            mvc.perform(asyncDispatch(result)).andExpect(status().isOk())
                    .andExpect(header().string("Content-Length", Integer.toString(data.length)))
                    .andExpect(header().string("X-Content-SHA256", hash))
                    .andExpect(header().string("Content-Encoding", "identity"))
                    .andExpect(content().bytes(data));
            assertFalse(Files.exists(path));
        } finally { Files.deleteIfExists(path); }
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void exportRejectsPageParameters() throws Exception {
        mvc.perform(get("/api/v1/metrics/export" + PERIOD + "&size=1"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(exports);
    }
}
