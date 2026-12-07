package com.projecterp.ponto.dtos.documents;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Documents dashboard (only the copies of the caller's companies): totals, the last 12 periods, the last 8 documents, the
 * 10 employees with most pending copies, the last 8 signatures and the signatures per day of the last 14 days.
 */
public record DocumentsPanelDTO(
        Totals totals,
        List<Period> byPeriod,
        List<Document> byDocument,
        List<PendingPerson> pending,
        List<Recent> recent,
        List<Day> days) {

    /** averageSimilarity: rounded mean of the signed copies (null without signatures) */
    public record Totals(
            int documents,
            int total,
            int signed,
            int pending,
            int seen,
            int last7Days,
            int pendingPersons,
            Integer averageSimilarity) {}

    public record Period(LocalDate periodStart, LocalDate periodEnd, int total, int signed) {}

    public record Document(int id, String title, int total, int signed) {}

    public record PendingPerson(int personId, String name, Long badge, int pending, LocalDateTime oldest) {}

    public record Recent(
            int signatureId, int documentId, String title, String name, LocalDateTime signedAt, Float similarity) {}

    /** day "yyyy-mm-dd" and how many copies were signed on it */
    public record Day(String day, int count) {}
}
