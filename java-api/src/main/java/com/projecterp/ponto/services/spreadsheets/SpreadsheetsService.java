package com.projecterp.ponto.services.spreadsheets;

import com.projecterp.ponto.dtos.spreadsheets.SpreadsheetDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Action;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Result;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.utils.EncryptUtils;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Settings -> Spreadsheets: for each registration the TEMPLATE (columns + instructions sheet), the EXPORT (what is
 * registered, in the same columns) and the IMPORT (creates what is new and changes what exists, by the key). Importing
 * goes through the services of each registration with the caller's credentials: the same validations, company scope
 * and change log as the screens. A row with an error does not stop the others. Exporting and importing back gives the
 * same registration, so the export is the best starting point for a mass change.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SpreadsheetsService {
    private static final int MAX_FILE = 15 * 1024 * 1024;
    static final String ROW_ADDRESS = "127.0.0.1";

    private final SpreadsheetCatalog catalog;

    /** the registrations the caller sees (the users one only for the master) */
    public List<SpreadsheetDTO.Item> list(CredentialsDTO who) {
        List<SpreadsheetDTO.Item> out = new ArrayList<>();
        for (Sheet s : catalog.all()) {
            if (s.masterOnly() && !who.master()) continue;
            List<SpreadsheetDTO.Column> columns = new ArrayList<>();
            for (Column c : s.columns()) columns.add(new SpreadsheetDTO.Column(c.title(), c.required()));
            out.add(new SpreadsheetDTO.Item(s.key(), s.title(), s.group(), s.about(), s.imports(), columns));
        }
        return out;
    }

    /** the template (no rows) or the export of a registration, as .xlsx */
    public SpreadsheetDTO.File file(String key, boolean template, CredentialsDTO who) {
        Sheet sheet = sheet(key, who);
        checkRole(who, sheet.readRole());
        try {
            byte[] content =
                    SpreadsheetFiles.write(sheet, template ? List.of() : sheet.export(new Context(who)), template);
            return new SpreadsheetDTO.File((template ? "modelo-" : "cadastro-") + sheet.key() + ".xlsx", content);
        } catch (IOException e) {
            throw new IllegalStateException("spreadsheet not written", e);
        }
    }

    /** imports a file (or only checks what it would do) */
    public SpreadsheetDTO.ImportResult importFile(
            String key, SpreadsheetDTO.ImportRequest request, CredentialsDTO who) {
        Sheet sheet = sheet(key, who);
        if (!sheet.imports()) throw new SheetException("\"" + sheet.title() + "\" é só para exportar.");
        checkRole(who, sheet.writeRole());
        List<Row> rows = read(sheet, decode(request.file()));
        if (Boolean.TRUE.equals(request.checkOnly())) return check(sheet, new Context(who), rows);
        CredentialsDTO rowWriter = rowWriter(who);
        return Credentials.runAs(rowWriter, () -> save(sheet, new Context(rowWriter), rows));
    }

    /**
     * Who the rows are saved as: the caller, with the address the rows have always been recorded with. Each row used to
     * be a request of the API to itself (127.0.0.1), so the change log, the system log and every audit column written by
     * a row carry 127.0.0.1; the import request itself keeps the caller's real address.
     */
    static CredentialsDTO rowWriter(CredentialsDTO who) {
        return new CredentialsDTO(
                who.sessionId(),
                who.userId(),
                who.login(),
                who.tenant(),
                who.schema(),
                who.companyIds(),
                who.master(),
                who.device(),
                who.deviceId(),
                who.employeeIds(),
                who.roles(),
                ROW_ADDRESS);
    }

    private Sheet sheet(String key, CredentialsDTO who) {
        Sheet s = catalog.find(key);
        if (s == null || (s.masterOnly() && !who.master())) throw new NotFoundException("Cadastro não encontrado.");
        return s;
    }

    private static void checkRole(CredentialsDTO who, String role) {
        if (!who.roles().contains(role)) throw new ForbiddenException("Sem permissão para esta operação.", "FORBIDDEN");
    }

    /** step 1: the file from base64 (a data URL is accepted), not empty and up to 15 MB */
    private static byte[] decode(String base64) {
        byte[] file;
        try {
            file = EncryptUtils.decodeBase64OrDataUrl(base64);
        } catch (IllegalArgumentException e) {
            throw new SheetException("Arquivo inválido.");
        }
        if (file.length == 0) throw new SheetException("Escolha a planilha (.xlsx ou .csv).");
        if (file.length > MAX_FILE) throw new SheetException("Planilha grande demais (máx. 15 MB).");
        return file;
    }

    /** step 2: the filled rows of the file */
    private static List<Row> read(Sheet sheet, byte[] file) {
        List<Row> rows;
        try {
            rows = SpreadsheetFiles.read(sheet, file);
        } catch (SheetException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            log.info("spreadsheet unreadable: {}", ExUtils.formatEx(e));
            throw new SheetException(
                    "Não foi possível ler a planilha: salve como Excel (.xlsx) ou CSV e tente de novo.");
        }
        if (rows.isEmpty()) throw new SheetException("Nenhuma linha preenchida na aba Dados.");
        return rows;
    }

    /** step 3a: what each row would do (create or update), the missing required columns and repeated keys */
    private static SpreadsheetDTO.ImportResult check(Sheet sheet, Context x, List<Row> rows) {
        Set<String> existing = sheet.existing(x);
        Set<String> seen = new HashSet<>();
        List<SpreadsheetDTO.RowResult> out = new ArrayList<>();
        int create = 0;
        int update = 0;
        int errors = 0;
        for (Row r : rows) {
            String key = sheet.keyOf(r);
            boolean exists = existing.contains(SheetValues.norm(key));
            String error = exists ? null : missingRequired(sheet, r);
            if (error == null && !sheet.grouped() && !seen.add(SheetValues.norm(key)))
                error = "Chave repetida na planilha (" + key + ").";
            Action action = error != null ? Action.ERROR : exists ? Action.UPDATE : Action.CREATE;
            if (action == Action.CREATE) create++;
            else if (action == Action.UPDATE) update++;
            else errors++;
            out.add(new SpreadsheetDTO.RowResult(r.number(), key, action.value(), error));
        }
        return new SpreadsheetDTO.ImportResult(true, out, create, update, errors, rows.size(), null);
    }

    private static String missingRequired(Sheet sheet, Row r) {
        for (Column c : sheet.columns())
            if (c.required() && !r.has(c.field())) return "Preencha \"" + c.title() + "\".";
        return null;
    }

    /** step 3b: saves the rows and counts what was created, updated and failed */
    private static SpreadsheetDTO.ImportResult save(Sheet sheet, Context x, List<Row> rows) {
        List<SpreadsheetDTO.RowResult> out = new ArrayList<>();
        int created = 0;
        int updated = 0;
        int errors = 0;
        for (Result r : sheet.saveAll(x, rows)) {
            if (r.action() == Action.ERROR) errors++;
            else if (r.action() == Action.CREATED) created++;
            else if (r.action() == Action.UPDATED) updated++;
            out.add(new SpreadsheetDTO.RowResult(r.row(), r.key(), r.action().value(), r.message()));
        }
        String message = sheet.title() + ": " + created + " criado(s), " + updated + " alterado(s)"
                + (errors > 0 ? ", " + errors + " com erro" : "") + ".";
        return new SpreadsheetDTO.ImportResult(false, out, created, updated, errors, rows.size(), message);
    }
}
