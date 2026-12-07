package ru.nodewatch.security;

import java.util.List;
import java.util.Map;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.server.resource.introspection.*;
import org.springframework.stereotype.Component;
import ru.nodewatch.service.SessionService;

/** Штатный bearer-фильтр Spring Security проверяет локальную сессию без внешнего OAuth-сервера. */
@Component
public class SessionIntrospector implements OpaqueTokenIntrospector {
    private final SessionService sessions;

    public SessionIntrospector(SessionService sessions) { this.sessions = sessions; }

    @Override
    public OAuth2AuthenticatedPrincipal introspect(String token) {
        try {
            if (!sessions.accepts(token)) {
                throw new BadOpaqueTokenException("Invalid session");
            }
            return new DefaultOAuth2AuthenticatedPrincipal("administrator", Map.of("sub", "administrator"),
                    List.of(new SimpleGrantedAuthority("ROLE_ADMIN")));
        } catch (DataAccessException | org.springframework.transaction.TransactionException exception) {
            throw new OAuth2IntrospectionException("Session storage unavailable");
        }
    }
}
