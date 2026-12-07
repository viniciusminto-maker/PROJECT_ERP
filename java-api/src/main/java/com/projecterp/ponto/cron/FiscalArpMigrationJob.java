package com.projecterp.ponto.cron;

import com.projecterp.ponto.dao.tenants.TenantsDAO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.fiscal.ArpRecordService;
import java.time.Duration;
import java.time.Instant;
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
 * The old WEB/APK punches migrate into the ARP of the REP-P (once per establishment, while it has no new punch). It used
 * to run inside the GET of the fiscal screen (a read that wrote fiscal records); now it is this job: 2 min after startup
 * and every day at 02:30 (business zone), for each tenant (tenants sharing database + schema run once).
 */
@Log4j2
@Component
@RequiredArgsConstructor
public class FiscalArpMigrationJob {
    static final Duration STARTUP_DELAY = Duration.ofMinutes(2);

    private final ArpRecordService arp;
    private final TenantsDAO tenants;
    private final TaskScheduler taskScheduler;

    @EventListener(ApplicationReadyEvent.class)
    public void afterStartup() {
        taskScheduler.schedule(this::migrateAll, Instant.now().plus(STARTUP_DELAY));
    }

    @Scheduled(cron = "0 30 2 * * *", zone = "America/Sao_Paulo")
    public void daily() {
        migrateAll();
    }

    void migrateAll() {
        Set<String> done = new HashSet<>();
        for (TenantsDAO.TenantRow t : tenants.list()) {
            if (!done.add(t.database() + "." + t.schema())) continue;
            try {
                ArpRecordService.Migration m =
                        Credentials.runAs(Credentials.system(t.id(), t.schema()), arp::migrateAll);
                int migrated = m.establishments().stream()
                        .mapToInt(ArpRecordService.SerialMigration::migrated)
                        .sum();
                if (migrated > 0) log.info("[arp] {}: {} old punch(es) migrated to the REP-P", t.id(), migrated);
            } catch (RuntimeException e) {
                log.error("[arp] {}: {}", t.id(), ExUtils.formatEx(e));
            }
        }
    }
}
