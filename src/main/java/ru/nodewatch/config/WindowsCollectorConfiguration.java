package ru.nodewatch.config;

import java.util.Locale;
import org.springframework.context.annotation.*;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

@Configuration(proxyBeanMethods = false)
@Profile("windows-collector")
@EnableScheduling
public class WindowsCollectorConfiguration {
    @Bean
    @Profile("audit-kafka")
    ThreadPoolTaskScheduler windowsAuditScheduler() {
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(1);
        scheduler.setThreadNamePrefix("windows-audit-");
        return scheduler;
    }

    @Bean
    ThreadPoolTaskScheduler windowsCollectorScheduler() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows")) {
            throw new IllegalStateException("windows-collector requires Windows; no substitute host data allowed");
        }
        var scheduler = new ThreadPoolTaskScheduler();
        scheduler.setPoolSize(2);
        scheduler.setThreadNamePrefix("windows-observation-");
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        scheduler.setAwaitTerminationSeconds(10);
        return scheduler;
    }
}
