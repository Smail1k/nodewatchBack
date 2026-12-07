package ru.nodewatch.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;
import org.springframework.security.crypto.keygen.StringKeyGenerator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.dto.IssuedSession;
import ru.nodewatch.entity.AdministratorSession;
import ru.nodewatch.repository.SessionRepository;

/** Жизненный цикл сессий; вызывается только после отдельной проверки пароля. */
@Service
@Transactional(readOnly = true)
public class SessionService {
    public static final Duration LIFETIME = Duration.ofHours(8);
    private final SessionRepository repository;
    private final Clock clock;
    private final StringKeyGenerator tokenGenerator;

    public SessionService(SessionRepository repository, Clock clock, StringKeyGenerator tokenGenerator) {
        this.repository = Objects.requireNonNull(repository);
        this.clock = Objects.requireNonNull(clock);
        this.tokenGenerator = Objects.requireNonNull(tokenGenerator);
    }

    /** Проверка логина/пароля и ограничение попыток выполняются вызывающим слоем. */
    @Transactional
    public IssuedSession issueAfterAuthentication() {
        String token = tokenGenerator.generateKey();
        Instant now = clock.instant();
        Instant expiresAt = now.plus(LIFETIME);
        repository.save(new AdministratorSession(digest(token), now, expiresAt));
        return new IssuedSession(token, expiresAt, now);
    }

    public boolean accepts(String token) {
        if (!canonical(token)) {
            return false;
        }
        Instant now = clock.instant();
        return repository.findById(digest(token)).filter(session -> session.activeAt(now)).isPresent();
    }

    @Transactional
    public boolean logout(String token) {
        if (!canonical(token)) {
            return false;
        }
        String hash = digest(token);
        Instant now = clock.instant();
        return repository.revoke(hash, now) == 1;
    }

    private static boolean canonical(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            return false;
        }
        byte[] decoded = Base64.getUrlDecoder().decode(token);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(decoded).equals(token);
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }
}
