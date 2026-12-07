package com.projecterp.ponto.utils;

import com.projecterp.ponto.model.FaceSimilarity;
import java.time.Duration;
import java.time.ZoneId;

/** Named business numbers that were loose literals in the code (review #7, item 17). */
public final class Constants {
    private Constants() {}

    /** time zone of the business dates (punches, closure, "today") */
    public static final ZoneId ZONE = ZoneId.of("America/Sao_Paulo");

    /** one day in milliseconds (the old 864e5) */
    public static final long DAY_MS = 86_400_000L;

    /** an app punch older than this (sent from the offline queue) is marked offline in the ARP (ms) */
    public static final long OFFLINE_LIMIT_MS = 180_000L;

    /** size of a face descriptor (face-api.js embedding) */
    public static final int FACE_DESCRIPTOR_SIZE = FaceSimilarity.DESCRIPTOR_SIZE;

    /** punches processed at the same time per tenant (fair queue) */
    public static final int PUNCH_CONCURRENCY = 4;

    /** how long a punch waits for its turn in that queue */
    public static final Duration PUNCH_QUEUE_TIMEOUT = Duration.ofSeconds(120);

    /** outbound HTTP calls (holiday APIs): connect timeout */
    public static final Duration HTTP_CONNECT_TIMEOUT = Duration.ofSeconds(15);

    /** outbound HTTP calls (holiday APIs): whole request timeout */
    public static final Duration HTTP_REQUEST_TIMEOUT = Duration.ofSeconds(30);

    /** login lock: failures in a row lock the key for this long */
    public static final Duration LOGIN_LOCK = Duration.ofMinutes(15);
}
