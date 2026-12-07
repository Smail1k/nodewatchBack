package ru.nodewatch.config;

import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
@Profile("audit-kafka")
@org.springframework.scheduling.annotation.EnableScheduling
public class AuditKafkaConfiguration {
    @Bean
    org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler auditOutboxScheduler() {
        var scheduler = new org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("audit-outbox-");
        return scheduler;
    }

    @Bean
    DefaultErrorHandler auditErrorHandler() {
        var handler = new DefaultErrorHandler(new FixedBackOff(1000L, FixedBackOff.UNLIMITED_ATTEMPTS));
        // Ошибка БД или сообщения не должна приводить к скрытому пропуску записи.
        handler.setClassifications(Map.of(Exception.class, true), true);
        handler.setAckAfterHandle(false);
        return handler;
    }
}
