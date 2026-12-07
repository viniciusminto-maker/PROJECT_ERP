package com.projecterp.ponto.dtos.log;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/** Settings -> change log (log_api) and system log (hs_tb_01981): filters, pages and the CSV export. */
public final class LogDTO {
    private LogDTO() {}

    /**
     * A row of the change log.
     *
     * @param changes field -> [before, after], only on the edit of a registration compared field by field
     * @param data the request body without secrets (CPF/PIS masked), when there is no field comparison
     */
    public record ChangeEntry(
            long id,
            LocalDateTime at,
            String user,
            String ip,
            String module,
            String action,
            String method,
            String route,
            String table,
            String record,
            Integer personId,
            String personName,
            Long badge,
            Map<String, List<String>> changes,
            JsonNode data) {}

    /** a page (100 rows) of the change log, with the module and user lists of the filters */
    public record ChangePage(long total, int page, List<ChangeEntry> items, List<String> modules, List<String> users) {}

    /**
     * The filters of the change log (null = not filtered).
     *
     * @param text part of the route, of the changes or of the data
     */
    public record ChangeFilter(
            LocalDate from, LocalDate to, String module, String action, String user, Integer personId, String text) {}

    /** a row of the system operations log */
    public record SystemEntry(
            long id,
            LocalDateTime at,
            String type,
            String table,
            String observation,
            String login,
            String ip,
            String user) {}

    /** a page (100 rows) of the system log, with the operation types of the filter */
    public record SystemPage(long total, int page, List<SystemEntry> items, List<String> types) {}

    /** the filters of the system log: part of each column (case-insensitive) and the exact id (null = not filtered) */
    public record SystemFilter(
            LocalDate from,
            LocalDate to,
            String type,
            String table,
            String observation,
            String login,
            String ip,
            String user,
            Integer id) {}

    /** a CSV export */
    public record CsvFile(String fileName, byte[] content) {}

    /** what is written for one successful write: who, module, action, the person and what changed (or the data) */
    public record ChangeRecord(
            String login,
            String ip,
            String module,
            String action,
            String method,
            String route,
            String table,
            String record,
            Integer personId,
            Map<String, List<String>> changes,
            String data) {}
}
