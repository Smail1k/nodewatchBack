package ru.nodewatch.controller;

import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.server.resource.authentication.BearerTokenAuthentication;
import org.springframework.web.bind.annotation.*;
import ru.nodewatch.dto.LoginRequest;
import ru.nodewatch.dto.SessionResponse;
import ru.nodewatch.service.AuthenticationService;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthenticationService authentication;

    public AuthController(AuthenticationService authentication) {
        this.authentication = authentication;
    }

    @PostMapping("/login")
    public ResponseEntity<SessionResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(authentication.login(request));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(BearerTokenAuthentication token) {
        authentication.logout(token.getToken().getTokenValue());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }
}
