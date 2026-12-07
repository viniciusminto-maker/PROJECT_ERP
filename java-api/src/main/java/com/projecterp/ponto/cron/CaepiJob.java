package com.projecterp.ponto.cron;

import com.projecterp.ponto.services.ppe.CaepiService;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/*
 * Official CA registry (CAEPI / MTE), was in ScheduledTasks: 60 s after startup only if the registry is empty (new
 * server), and every day at 03:15 (business zone), only from the government file and without anyone clicking.
 */
@Component
@RequiredArgsConstructor
public class CaepiJob {
    static final Duration STARTUP_DELAY = Duration.ofSeconds(60);

    private final CaepiService caepiService;
    private final TaskScheduler taskScheduler;

    @EventListener(ApplicationReadyEvent.class)
    public void afterStartup() {
        taskScheduler.schedule(caepiService::refreshIfEmpty, Instant.now().plus(STARTUP_DELAY));
    }

    @Scheduled(cron = "0 15 3 * * *", zone = "America/Sao_Paulo")
    public void daily() {
        caepiService.refreshInBackground();
    }
}
