package ru.nodewatch.config;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.*;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.DefaultOAuth2AuthenticatedPrincipal;
import org.springframework.security.oauth2.server.resource.introspection.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import ru.nodewatch.controller.AuthController;
import ru.nodewatch.controller.OverviewController;
import ru.nodewatch.domain.Freshness;
import ru.nodewatch.dto.FreshnessDto;
import ru.nodewatch.dto.IssuedSession;
import ru.nodewatch.dto.LatestMetricsResponse;
import ru.nodewatch.dto.OverviewResponse;
import ru.nodewatch.service.AuthenticationService;
import ru.nodewatch.service.OverviewReader;
import ru.nodewatch.service.SessionService;
import ru.nodewatch.web.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = {AuthController.class, OverviewController.class})
@Import({SecurityConfiguration.class, ApiErrors.class, ApiExceptionHandler.class, RequestValidationAdvice.class, AuthenticationService.class})
class SecurityConfigurationTest {
    @Autowired private MockMvc mvc;
    @MockitoBean private AuthenticationManager authenticationManager;
    @MockitoBean private SessionService sessions;
    @MockitoBean private OpaqueTokenIntrospector introspector;
    @MockitoBean private OverviewReader reader;

    private void authorize() {
        when(introspector.introspect("test-token")).thenReturn(new DefaultOAuth2AuthenticatedPrincipal(
                "administrator", Map.of("sub", "administrator"),
                List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))));
    }

    @Test
    void anonymousRequestsCannotAccessMonitoringOrSettings() throws Exception {
        for (String path : new String[]{"/api/v1/overview", "/api/v1/settings",
                "/api/v1/events", "/api/v1/metrics/export"}) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                    .andExpect(jsonPath("$.requestId").isNotEmpty());
        }
    }

    @Test
    void validLoginReturnsBearerSessionWithoutCookie() throws Exception {
        when(authenticationManager.authenticate(any())).thenReturn(
                UsernamePasswordAuthenticationToken.authenticated("admin", null, List.of()));
        Instant now = Instant.parse("2026-11-23T09:00:00Z");
        when(sessions.issueAfterAuthentication()).thenReturn(new IssuedSession(
                "test-token", now.plusSeconds(28800), now));
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"login\":\"admin\",\"password\":\"test-fixture\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.accessToken").value("test-token"))
                .andExpect(jsonPath("$.expiresAt").value("2026-11-23T17:00:00Z"))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(header().string("Cache-Control", "no-store"));
    }

    @Test
    void rejectedPasswordCannotIssueSession() throws Exception {
        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("hidden"));
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"login\":\"admin\",\"password\":\"wrong\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        verifyNoInteractions(sessions);
    }

    @Test
    void invalidLoginPayloadCannotReachAuthentication() throws Exception {
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"login\":\"\",\"password\":\"\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(authenticationManager, sessions);
    }

    @Test
    void absentMeasurementsRemainUnknownOnAuthorizedOverview() throws Exception {
        authorize();
        Instant now = Instant.parse("2026-11-23T09:00:00Z");
        var metrics = new LatestMetricsResponse(now,
                new FreshnessDto(null, Freshness.State.UNKNOWN, 30), null);
        when(reader.overview()).thenReturn(new OverviewResponse(now, null, metrics, List.of(), 0));
        mvc.perform(get("/api/v1/overview").header("Authorization", "Bearer test-token"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.metrics.freshness.state").value("UNKNOWN"))
                .andExpect(jsonPath("$.metrics.sample").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.hostname").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void revokedOrExpiredTokenIsRejected() throws Exception {
        when(introspector.introspect("test-token")).thenThrow(new BadOpaqueTokenException("Invalid session"));
        mvc.perform(get("/api/v1/overview").header("Authorization", "Bearer test-token"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(reader);
    }

    @Test
    void unavailableSessionStorageReturns503RatherThan401() throws Exception {
        when(introspector.introspect("test-token")).thenThrow(new OAuth2IntrospectionException("Unavailable"));
        mvc.perform(get("/api/v1/overview").header("Authorization", "Bearer test-token"))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("UNAVAILABLE"));
    }

    @Test
    void overviewRejectsUnsupportedParameters() throws Exception {
        authorize();
        mvc.perform(get("/api/v1/overview?unused=1").header("Authorization", "Bearer test-token"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(reader);
    }

    @Test
    void logoutRevokesTokenAndReturns204() throws Exception {
        authorize();
        when(sessions.logout("test-token")).thenReturn(true, false);
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer test-token"))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer test-token"))
                .andExpect(status().isUnauthorized());
    }
}
