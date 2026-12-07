package ru.nodewatch.controller;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.server.resource.introspection.OpaqueTokenIntrospector;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import ru.nodewatch.config.SecurityConfiguration;
import ru.nodewatch.dto.*;
import ru.nodewatch.service.EventReader;
import ru.nodewatch.web.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(EventController.class)
@Import({SecurityConfiguration.class, ApiErrors.class, ApiExceptionHandler.class, EventQueryAdvice.class})
class EventControllerTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private EventReader reader;
    @MockitoBean private OpaqueTokenIntrospector introspector;
    private static final String PERIOD = "?from=2026-11-29T09:00:00Z&to=2026-11-29T10:00:00Z";

    @Test
    void anonymousAccessIsRejected() throws Exception {
        mvc.perform(get("/api/v1/events" + PERIOD)).andExpect(status().isUnauthorized());
        verifyNoInteractions(reader);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void validPeriodUsesContractDefaults() throws Exception {
        when(reader.list(any())).thenReturn(new EventPage(Instant.parse("2026-11-29T10:00:00Z"),
                List.of(), 0, 50, 0));
        mvc.perform(get("/api/v1/events" + PERIOD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0)).andExpect(jsonPath("$.size").value(50));
        verify(reader).list(new EventQuery(Instant.parse("2026-11-29T09:00:00Z"),
                Instant.parse("2026-11-29T10:00:00Z"), null, null, null, null, 0, 50, "desc"));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void invalidFiltersNeverReachService() throws Exception {
        for (String suffix : new String[]{"&size=201", "&size=0", "&page=-1", "&order=other",
                "&category=INVENTED", "&outcome=wrong", "&unexpected=value", "&page=0&page=1"}) {
            mvc.perform(get("/api/v1/events" + PERIOD + suffix)).andExpect(status().isBadRequest());
        }
        mvc.perform(get("/api/v1/events")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/events?from=2026-11-29T10:00:00Z&to=2026-11-29T09:00:00Z"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(reader);
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void unknownEventProduces404AndInvalidUuidProduces400() throws Exception {
        when(reader.get(any())).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        mvc.perform(get("/api/v1/events/00000000-0000-0000-0000-000000000001"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/v1/events/not-a-uuid")).andExpect(status().isBadRequest());
    }
}
