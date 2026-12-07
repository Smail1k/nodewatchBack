package ru.nodewatch.config;

import java.time.Clock;
import java.util.Base64;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.keygen.Base64StringKeyGenerator;
import org.springframework.security.crypto.keygen.StringKeyGenerator;

@Configuration(proxyBeanMethods = false)
public class SessionConfiguration {
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    StringKeyGenerator sessionTokenGenerator() {
        return new Base64StringKeyGenerator(Base64.getUrlEncoder().withoutPadding(), 32);
    }
}
