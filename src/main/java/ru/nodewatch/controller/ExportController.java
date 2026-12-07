package ru.nodewatch.controller;

import java.io.IOException;
import java.nio.file.Files;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.Callable;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.async.*;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import ru.nodewatch.dto.*;
import ru.nodewatch.service.CsvExportService;

@RestController
@RequestMapping("/api/v1")
public class ExportController {
    public static final String FILE_ATTRIBUTE = ExportController.class.getName() + ".file";
    private final CsvExportService exports;
    public ExportController(CsvExportService exports) { this.exports = exports; }

    @GetMapping("/metrics/export")
    public ResponseEntity<StreamingResponseBody> metrics(@Valid @ModelAttribute PeriodQuery query,
            HttpServletRequest request) throws IOException, NoSuchAlgorithmException {
        return response(exports.metrics(query), "metrics", request);
    }
    @GetMapping("/events/export")
    public ResponseEntity<StreamingResponseBody> events(@Valid @ModelAttribute EventQuery query,
            HttpServletRequest request) throws IOException, NoSuchAlgorithmException {
        return response(exports.events(query), "events", request);
    }
    @GetMapping("/alerts/export")
    public ResponseEntity<StreamingResponseBody> alerts(@Valid @ModelAttribute AlertQuery query,
            HttpServletRequest request) throws IOException, NoSuchAlgorithmException {
        return response(exports.alerts(query), "alerts", request);
    }

    private ResponseEntity<StreamingResponseBody> response(PreparedExport file, String dataset,
            HttpServletRequest request) {
        request.setAttribute(FILE_ATTRIBUTE, file);
        WebAsyncUtils.getAsyncManager(request).registerCallableInterceptor(FILE_ATTRIBUTE,
                new CallableProcessingInterceptor() {
                    @Override
                    public <T> void afterCompletion(NativeWebRequest ignored, Callable<T> task) throws Exception {
                        file.close();
                    }
                });
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .contentLength(file.size()).cacheControl(CacheControl.noStore())
                .header("Content-Disposition", "attachment; filename=\"nodewatch-" + dataset + ".csv\"")
                .header("X-Content-SHA256", file.sha256()).header("Content-Encoding", "identity")
                .body(output -> { try (file) { Files.copy(file.path(), output); } });
    }
}
