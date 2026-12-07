package ru.nodewatch.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import ru.nodewatch.entity.AdministratorSession;
import ru.nodewatch.repository.SessionRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/** Проверяет сервис с генератором Spring Security и Mockito-репозиторием. */
class SessionServiceTest {
    private static final Instant NOW = Instant.parse("2026-11-23T09:00:00Z");
    private final SessionRepository repository = mock(SessionRepository.class);

    @Test
    void issuanceStoresOnlyHashAndMarksEntityAsNew() {
        var service = at(NOW);
        var first = service.issueAfterAuthentication();
        var second = service.issueAfterAuthentication();
        var saved = ArgumentCaptor.forClass(AdministratorSession.class);
        verify(repository, times(2)).save(saved.capture());
        assertNotEquals(first.accessToken(), second.accessToken());
        assertEquals(43, first.accessToken().length());
        assertEquals(NOW.plusSeconds(28800), first.expiresAt());
        assertEquals(NOW, first.serverTime());
        assertFalse(first.toString().contains(first.accessToken()));
        for (var session : saved.getAllValues()) {
            assertTrue(session.getTokenHash().matches("[0-9a-f]{64}"));
            assertNull(session.getVersion());
            assertNull(session.getRevokedAt());
        }
    }

    @Test
    void expiryAndRevocationAreEnforcedOnRead() {
        var issued = at(NOW).issueAfterAuthentication();
        var saved = ArgumentCaptor.forClass(AdministratorSession.class);
        verify(repository).save(saved.capture());
        var session = saved.getValue();
        when(repository.findById(session.getTokenHash())).thenReturn(Optional.of(session));
        assertFalse(at(NOW.minusNanos(1)).accepts(issued.accessToken()));
        assertTrue(at(NOW).accepts(issued.accessToken()));
        assertTrue(at(issued.expiresAt().minusNanos(1)).accepts(issued.accessToken()));
        assertFalse(at(issued.expiresAt()).accepts(issued.accessToken()));
        assertFalse(at(issued.expiresAt().plusSeconds(1)).accepts(issued.accessToken()));
        var revoked = mock(AdministratorSession.class);
        when(revoked.activeAt(NOW)).thenReturn(false);
        when(repository.findById(session.getTokenHash())).thenReturn(Optional.of(revoked));
        assertFalse(at(NOW).accepts(issued.accessToken()));
    }

    @Test
    void invalidTokensDoNotReachRepository() {
        for (String token : new String[]{null, "", " ", "x".repeat(43),
                "A".repeat(42) + "B", "A".repeat(43) + "=", "Bearer " + "A".repeat(43)}) {
            assertFalse(at(NOW).accepts(token));
            assertFalse(at(NOW).logout(token));
        }
        verifyNoInteractions(repository);
    }

    @Test
    void unknownTokenIsRejected() {
        when(repository.findById(anyString())).thenReturn(Optional.empty());
        assertFalse(at(NOW).accepts("A".repeat(43)));
    }

    @Test
    void logoutUsesAtomicUpdateResultWithoutPriorRead() {
        var issued = at(NOW).issueAfterAuthentication();
        var saved = ArgumentCaptor.forClass(AdministratorSession.class);
        verify(repository).save(saved.capture());
        String hash = saved.getValue().getTokenHash();
        when(repository.revoke(hash, NOW)).thenReturn(1, 0);
        assertTrue(at(NOW).logout(issued.accessToken()));
        assertFalse(at(NOW).logout(issued.accessToken()));
        verify(repository, never()).findById(anyString());
        verify(repository, times(2)).revoke(hash, NOW);
    }

    private SessionService at(Instant time) {
        return new SessionService(repository, Clock.fixed(time, ZoneOffset.UTC),
                new Base64StringKeyGenerator(Base64.getUrlEncoder().withoutPadding(), 32));
    }
}
