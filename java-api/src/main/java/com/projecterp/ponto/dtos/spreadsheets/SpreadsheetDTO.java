package com.projecterp.ponto.dtos.spreadsheets;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Size;
import java.util.List;

/** Settings -> Spreadsheets: the registrations, the template/export file and the import. */
public final class SpreadsheetDTO {
    private SpreadsheetDTO() {}

    /** a column of the sheet: its title in the file and whether it is required to create */
    public record Column(String title, boolean required) {}

    /** a registration: key (of the routes), title, menu group, how the key works, whether it imports, its columns */
    public record Item(String key, String title, String group, String about, boolean imports, List<Column> columns) {}

    /**
     * An import: the file as base64 (a data URL prefix is accepted), and checkOnly=true to only show what would be done.
     */
    public record ImportRequest(
            @Size(max = 21_000_000, message = "Planilha grande demais (máx. 15 MB).") String file, Boolean checkOnly) {}

    /**
     * What happened to a row. action: create/update/error (check) or created/updated/unchanged/error (import); message:
     * the error, the reason of "unchanged" or a detail of "updated" (PT-BR).
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record RowResult(int row, String key, String action, String message) {}

    /**
     * The result of an import or of its check: the rows, how many were (or would be) created and updated, the errors,
     * the total and, after importing, the summary message.
     */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ImportResult(
            boolean checkOnly, List<RowResult> rows, int created, int updated, int errors, int total, String message) {}

    /** an .xlsx to download */
    public record File(String fileName, byte[] content) {}
}
