package com.projecterp.ponto.services.spreadsheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dtos.spreadsheets.SpreadsheetDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.utils.Roles;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The import steps (decode, read, check, save, summary) with a registration of the test; and the .xlsx round trip. */
class SpreadsheetsServiceTest {
    /** a registration kept in memory: code 1 exists; "999" fails with a rule of the service */
    static class FakeSheet extends Sheet {
        final List<String> saved = new ArrayList<>();

        FakeSheet() {
            super(
                    "fake",
                    "Teste",
                    "Cadastros",
                    "Chave: Código.",
                    List.of(required("Código", "code", "", "1"), optional("Descrição", "description", "", "")));
        }

        @Override
        public String readRole() {
            return Roles.ROLE_REGISTRATIONS_READ;
        }

        @Override
        public String writeRole() {
            return Roles.ROLE_REGISTRATIONS_WRITE;
        }

        @Override
        public List<SheetModel.Line> export(Context x) {
            return List.of(new SheetModel.Line().set(column(0), "001").set(column(1), "UM"));
        }

        @Override
        public String keyOf(Row r) {
            return r.text("code");
        }

        @Override
        public Set<String> existing(Context x) {
            return Set.of("1");
        }

        @Override
        protected Saved save(Context x, Row r) {
            if (r.text("code").equals("999")) throw new BusinessException("Código reservado.");
            saved.add(r.text("code"));
            return r.text("code").equals("1") ? Saved.UPDATED : Saved.CREATED;
        }
    }

    private static CredentialsDTO who(Set<String> roles) {
        return new CredentialsDTO(1L, 1L, "rh", "t", "s", null, false, false, null, Set.of(), roles, "127.0.0.1");
    }

    private static String csv(String s) {
        return Base64.getEncoder().encodeToString(("﻿" + s).getBytes(StandardCharsets.UTF_8));
    }

    private final FakeSheet sheet = new FakeSheet();
    private final SpreadsheetsService service = service(sheet);

    private static SpreadsheetsService service(Sheet sheet) {
        SpreadsheetCatalog catalog = mock(SpreadsheetCatalog.class);
        when(catalog.find("fake")).thenReturn(sheet);
        when(catalog.all()).thenReturn(List.of(sheet));
        return new SpreadsheetsService(catalog);
    }

    private final CredentialsDTO panel = who(Roles.forPanelUser(false, false));

    @Test
    void checkSaysWhatEachRowWouldDo() {
        SpreadsheetDTO.ImportResult r = service.importFile(
                "fake", new SpreadsheetDTO.ImportRequest(csv("Código;Descrição\n1;A\n2;B\n2;C\n;D\n"), true), panel);
        assertTrue(r.checkOnly());
        assertEquals(1, r.created());
        assertEquals(1, r.updated());
        assertEquals(2, r.errors()); // the repeated key and the row without the required code
        assertEquals("update", r.rows().get(0).action());
        assertEquals("Chave repetida na planilha (2).", r.rows().get(2).message());
        assertEquals("Preencha \"Código\".", r.rows().get(3).message());
        assertTrue(sheet.saved.isEmpty());
    }

    @Test
    void importSavesEveryRowAndAnErrorDoesNotStopTheOthers() {
        SpreadsheetDTO.ImportResult r =
                service.importFile("fake", new SpreadsheetDTO.ImportRequest(csv("Código\n1\n999\n3\n"), false), panel);
        assertEquals(1, r.created());
        assertEquals(1, r.updated());
        assertEquals(1, r.errors());
        assertEquals("Código reservado.", r.rows().get(1).message());
        assertEquals(3, r.rows().get(1).row());
        assertEquals("Teste: 1 criado(s), 1 alterado(s), 1 com erro.", r.message());
        assertEquals(List.of("1", "3"), sheet.saved);
    }

    @Test
    void refusesWhatCannotBeRead() {
        assertThrows(
                SheetException.class,
                () -> service.importFile(
                        "fake", new SpreadsheetDTO.ImportRequest(csv("Nada;Errado\n1;2\n"), true), panel));
        assertThrows(
                SheetException.class,
                () -> service.importFile("fake", new SpreadsheetDTO.ImportRequest("", true), panel));
        assertThrows(
                SheetException.class,
                () -> service.importFile("fake", new SpreadsheetDTO.ImportRequest("@@@", true), panel));
        assertThrows(
                NotFoundException.class,
                () -> service.importFile("nope", new SpreadsheetDTO.ImportRequest(csv("Código\n1\n"), true), panel));
        assertThrows(
                ForbiddenException.class,
                () -> service.importFile(
                        "fake",
                        new SpreadsheetDTO.ImportRequest(csv("Código\n1\n"), true),
                        who(Set.of(Roles.ROLE_USER))));
    }

    @Test
    void exportedFileIsReadBackWithTheSameValues() throws Exception {
        SpreadsheetDTO.File f = service.file("fake", false, panel);
        assertEquals("cadastro-fake.xlsx", f.fileName());
        assertEquals('P', f.content()[0]);
        List<Row> rows = SpreadsheetFiles.read(sheet, f.content());
        assertEquals(1, rows.size());
        assertEquals("001", rows.get(0).text("code")); // kept as text (leading zeros)
        assertEquals("UM", rows.get(0).text("description"));
        assertEquals(2, rows.get(0).number());
        assertEquals("modelo-fake.xlsx", service.file("fake", true, panel).fileName());
    }

    @Test
    void sheetValues() {
        assertEquals("101", SheetValues.code(101.0));
        assertEquals("101", SheetValues.code("101.00"));
        assertEquals(1234.5, SheetValues.number("1.234,5", "x"));
        assertEquals("2026-02-01", SheetValues.isoDate("1/2/2026", "x"));
        assertEquals("01/02/2026", SheetValues.brDate("2026-02-01T00:00"));
        assertEquals(Boolean.TRUE, SheetValues.yesNo("Sim"));
        assertEquals(Boolean.FALSE, SheetValues.yesNo("não"));
        assertThrows(SheetException.class, () -> SheetValues.yesNo("talvez"));
        assertThrows(SheetException.class, () -> SheetValues.isoDate("32-13", "Data"));
    }
}
