package ru.nodewatch.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import ru.nodewatch.repository.AdministratorRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Реальные Security/JPA/PBKDF2 с отдельной PostgreSQL; все изменения откатываются. */
@SpringBootTest(properties = "nodewatch.export.directory=${java.io.tmpdir}/nodewatch-test-${random.uuid}")
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "NODEWATCH_TEST_DB_URL", matches = ".+")
@TestPropertySource(properties = {
        "nodewatch.retention.enabled=false",
        "spring.datasource.url=${NODEWATCH_TEST_DB_URL}",
        "spring.datasource.username=${NODEWATCH_TEST_DB_USER}",
        "spring.datasource.password=${NODEWATCH_TEST_DB_PASSWORD}"
})
class AuthIntegrationTest {
    @Autowired private MockMvc mvc;
    @Autowired private AdministratorRepository administrators;
    @Autowired private PasswordEncoder encoder;
    @Autowired private Clock clock;
    @Autowired private ObjectMapper mapper;
    @Autowired private jakarta.persistence.EntityManager entityManager;

    @Test
    void administratorCanLoginReadOverviewAndLogout() throws Exception {
        assertFalse(administrators.existsById((short) 1), "Use a separate empty test database");
        String hash = encoder.encode("integration-test-password");
        assertNotEquals("integration-test-password", hash);
        assertEquals(1, administrators.provision("integration-test", hash, clock.instant()));
        assertEquals(0, administrators.provision("replacement", encoder.encode("another-password"), clock.instant()));
        var login = mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"login\":\"integration-test\",\"password\":\"integration-test-password\"}"))
                .andExpect(status().isOk()).andReturn();
        String token = mapper.readTree(login.getResponse().getContentAsString()).get("accessToken").asText();
        entityManager.flush();
        entityManager.clear();
        mvc.perform(get("/api/v1/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.metrics.freshness.state").value("UNKNOWN"));
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/v1/overview").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                .content("{\"login\":\"integration-test\",\"password\":\"incorrect\"}"))
                .andExpect(status().isUnauthorized());
    }
}
