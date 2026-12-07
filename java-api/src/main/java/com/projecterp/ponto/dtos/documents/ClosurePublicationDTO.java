package com.projecterp.ponto.dtos.documents;

import java.time.LocalDate;
import java.util.List;

/**
 * What the period closure publishes for the employees to sign: the time card of each employee of the closed period
 * (timeCard) and up to 10 attached files, all for the employees closed without error.
 */
public record ClosurePublicationDTO(
        Integer companyId,
        String companyName,
        LocalDate periodStart,
        LocalDate periodEnd,
        List<Integer> personIds,
        boolean timeCard,
        List<Attachment> attachments) {

    /** an attached file (same fields as ConvertRequestDTO) and its title (default: the file name without extension) */
    public record Attachment(String title, String fileName, String html, String base64) {}

    /** how many time cards and attachments were published and what failed (per employee or per attachment) */
    public record Result(int timeCards, int attachments, List<Failure> failures) {}

    /** personId for a time card, attachment (file name) for an attached file; error = the message */
    public record Failure(Integer personId, String attachment, String error) {}
}
