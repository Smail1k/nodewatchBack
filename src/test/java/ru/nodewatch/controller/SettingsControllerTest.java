package ru.nodewatch.controller;

import java.util.List;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.nodewatch.config.SecurityConfiguration;
import ru.nodewatch.dto.SettingsDto;
import ru.nodewatch.service.SettingsService;
import ru.nodewatch.web.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SettingsController.class)
@Import({SecurityConfiguration.class, ApiErrors.class, ApiExceptionHandler.class, RequestValidationAdvice.class})
class SettingsControllerTest {
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @MockitoBean private SettingsService settings;
    @MockitoBean private OpaqueTokenIntrospector introspector;

    private SettingsDto initial() {
        return new SettingsDto(0L, 5, 10, 30, 90, 90, List.of(), List.of(), List.of(), List.of());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void staleUpdateReturns409AndNoImplementationPropertiesLeak() throws Exception {
        when(settings.get()).thenReturn(initial());
        mvc.perform(get("/api/v1/settings")).andExpect(status().isOk())
                .andExpect(jsonPath("$.revision").value(0)).andExpect(jsonPath("$.consistent").doesNotExist());
        when(settings.replace(any())).thenThrow(new OptimisticLockingFailureException("test conflict"));
        mvc.perform(put("/api/v1/settings").contentType("application/json").content(mapper.writeValueAsBytes(initial())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("REVISION_CONFLICT"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void invalidIntervalsDoNotReachService() throws Exception {
        var json = mapper.valueToTree(initial());
        ((com.fasterxml.jackson.databind.node.ObjectNode) json).put("metricIntervalSeconds", 0);
        mvc.perform(put("/api/v1/settings").contentType("application/json").content(json.toString()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(settings);
    }
}
