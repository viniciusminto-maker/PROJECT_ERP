package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.exceptions.BusyException;
import com.projecterp.ponto.utils.Constants;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

/*
 * Punch queue per tenant: at most Constants.PUNCH_CONCURRENCY punches being written at the same time (the pool has 10
 * connections and the NSR lock serializes the series). The others wait HERE, in arrival order, instead of waiting for
 * a pool connection and timing out: no punch is lost at the peak.
 */
@Component
public class PunchQueue {
    static final String BUSY_MESSAGE = "Muitas batidas ao mesmo tempo; tente de novo em instantes.";

    private final ConcurrentHashMap<String, Semaphore> queues = new ConcurrentHashMap<>();

    /** waits for a turn of the tenant (fair); throws BusyException after Constants.PUNCH_QUEUE_TIMEOUT */
    public Semaphore enter(String tenant) {
        Semaphore s = queues.computeIfAbsent(
                tenant == null ? "" : tenant, k -> new Semaphore(Constants.PUNCH_CONCURRENCY, true));
        try {
            if (s.tryAcquire(Constants.PUNCH_QUEUE_TIMEOUT.toMillis(), TimeUnit.MILLISECONDS)) return s;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        throw new BusyException(BUSY_MESSAGE);
    }
}
