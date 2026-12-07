package com.projecterp.ponto.cron;

import com.projecterp.ponto.services.calendars.HolidaysService;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/*
 * Holiday cache (was in ScheduledTasks): 90 s after startup only if the cache is empty, and every day at 03:30 (business
 * zone). It ONLY queries the public APIs and keeps the cache; it never changes a calendar.
 */
@Component
@RequiredArgsConstructor
public class HolidayCacheJob {
    static final Duration STARTUP_DELAY = Duration.ofSeconds(90);

    private final HolidaysService holidaysService;
    private final TaskScheduler taskScheduler;

    @EventListener(ApplicationReadyEvent.class)
    public void afterStartup() {
        taskScheduler.schedule(holidaysService::cacheIfEmpty, Instant.now().plus(STARTUP_DELAY));
    }

    @Scheduled(cron = "0 30 3 * * *", zone = "America/Sao_Paulo")
    public void daily() {
        holidaysService.refreshCache();
    }
}
