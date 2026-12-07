package ru.nodewatch.service;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;
import ru.nodewatch.dto.LoginRequest;
import ru.nodewatch.dto.SessionResponse;

@Service
public class AuthenticationService {
    private final AuthenticationManager authenticationManager;
    private final SessionService sessions;

    public AuthenticationService(AuthenticationManager authenticationManager, SessionService sessions) {
        this.authenticationManager = authenticationManager;
        this.sessions = sessions;
    }

    public SessionResponse login(LoginRequest request) {
        authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(
                request.login(), request.password()));
        var issued = sessions.issueAfterAuthentication();
        return new SessionResponse(issued.accessToken(), "Bearer", issued.expiresAt(), issued.serverTime());
    }

    public void logout(String token) {
        if (!sessions.logout(token)) {
            throw new BadCredentialsException("Invalid session");
        }
    }
}
