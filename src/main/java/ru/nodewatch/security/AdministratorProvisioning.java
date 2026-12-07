package ru.nodewatch.security;

import java.io.Console;
import java.nio.CharBuffer;
import java.time.Clock;
import java.util.Arrays;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import ru.nodewatch.entity.Administrator;
import ru.nodewatch.repository.AdministratorRepository;

/** Одноразовая локальная настройка без передачи пароля в argv, окружение или логи. */
@Component
@Profile("provision-admin")
public class AdministratorProvisioning implements ApplicationRunner {
    private final AdministratorRepository repository;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final ConfigurableApplicationContext context;

    public AdministratorProvisioning(AdministratorRepository repository, PasswordEncoder encoder,
            Clock clock, ConfigurableApplicationContext context) {
        this.repository = repository;
        this.encoder = encoder;
        this.clock = clock;
        this.context = context;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            if (!context.getEnvironment().getProperty("spring.main.web-application-type", "")
                    .equalsIgnoreCase("none")) {
                throw new IllegalStateException("Provisioning requires web-application-type=none");
            }
            if (repository.existsById((short) 1)) {
                throw new IllegalStateException("Administrator already exists");
            }
            Console console = System.console();
            if (console == null) {
                throw new IllegalStateException("Interactive terminal required; use java -jar");
            }
            String login = console.readLine("Login: ");
            if (login == null || login.isBlank() || login.length() > 128) {
                throw new IllegalArgumentException("Invalid login");
            }
            char[] password = console.readPassword("Password (at least 12 characters): ");
            char[] repeated = console.readPassword("Repeat password: ");
            try {
                if (password == null || password.length < 12 || !Arrays.equals(password, repeated)) {
                    throw new IllegalArgumentException("Password is too short or does not match");
                }
                String hash = encoder.encode(CharBuffer.wrap(password));
                if (repository.provision(login, hash, clock.instant()) != 1) {
                    throw new IllegalStateException("Administrator already exists");
                }
                console.printf("Administrator created.%n");
            } finally {
                if (password != null) Arrays.fill(password, '\0');
                if (repeated != null) Arrays.fill(repeated, '\0');
            }
        } finally {
            context.close();
        }
    }
}
