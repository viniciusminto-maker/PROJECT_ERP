package com.projecterp.ponto.cron;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.dao.tenants.TenantsDAO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.dayopening.DayOpeningService;
import com.projecterp.ponto.utils.DateUtils;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/*
 * Day opening of every tenant (was ScheduledTasks.openDay): at 00:05 (business zone) today is opened and calculated for
 * each active employee. DAY_OPENING=0 turns it off; DAY_OPENING_ON_STARTUP=1 also runs it 3 min after startup (for the
 * current day of a release in the middle of the day). Tenants sharing database + schema run once.
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class DayOpeningJob {
    static final Duration STARTUP_DELAY = Duration.ofMinutes(3);

    private final DayOpeningService dayOpening;
    private final TenantsDAO tenants;
    private final TaskScheduler taskScheduler;

    @EventListener(ApplicationReadyEvent.class)
    public void afterStartup() {
        if (enabled() && "1".equals(AppConfig.env("DAY_OPENING_ON_STARTUP", "0")))
            taskScheduler.schedule(this::openToday, Instant.now().plus(STARTUP_DELAY));
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "America/Sao_Paulo")
    public void daily() {
        if (enabled()) openToday();
    }

    static boolean enabled() {
        return !"0".equals(AppConfig.env("DAY_OPENING", "1"));
    }

    void openToday() {
        LocalDate today = DateUtils.todayDate();
        Set<String> done = new HashSet<>();
        for (TenantsDAO.TenantRow t : tenants.list()) {
            if (!done.add(t.database() + "." + t.schema())) continue;
            long start = System.currentTimeMillis();
            try {
                DayOpeningService.Result r =
                        Credentials.runAs(Credentials.system(t.id(), t.schema()), () -> dayOpening.execute(today));
                log.info(
                        "[day opening] {} {}: {} day(s) opened and calculated, {} failure(s) in {} s{}",
                        t.id(),
                        today,
                        r.opened(),
                        r.failures().size(),
                        (System.currentTimeMillis() - start) / 1000,
                        r.failures().isEmpty()
                                ? ""
                                : " - "
                                        + String.join(
                                                "; ",
                                                r.failures()
                                                        .subList(
                                                                0,
                                                                Math.min(
                                                                        5,
                                                                        r.failures()
                                                                                .size()))));
            } catch (RuntimeException e) {
                log.error("[day opening] {}: {}", t.id(), ExUtils.formatEx(e));
            }
        }
    }
}
