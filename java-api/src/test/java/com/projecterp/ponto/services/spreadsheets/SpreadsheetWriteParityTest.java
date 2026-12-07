package com.projecterp.ponto.services.spreadsheets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dtos.ai.AiDTO;
import com.projecterp.ponto.dtos.spreadsheets.SpreadsheetDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.services.spreadsheets.sheets.EventsSheetAccess;
import com.projecterp.ponto.utils.Roles;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/*
 * The spreadsheet import writes what production (8684ec2) wrote: the values read the way each registration read the
 * text the sheet sent, and every row saved as a request of the API to itself (127.0.0.1 in every log and audit column).
 */
class SpreadsheetWriteParityTest {

    @Test
    void personValuesAreReadAsTheRegistrationReadTheText() {
        assertNull(SheetValues.plainNumber("1234,56")); // a decimal comma was no number: the salary went empty
        assertEquals(1234.56, SheetValues.plainNumber(" 1234.56 "));
        assertEquals(1000.0, SheetValues.plainNumber("1e3"));
        assertNull(SheetValues.plainNumber("R$ 10"));
        assertEquals(2, SheetValues.leadingInteger("2,5"));
        assertEquals(3, SheetValues.leadingInteger(" 3a"));
        assertNull(SheetValues.leadingInteger("x"));
        assertEquals(Boolean.TRUE, SheetValues.filled("Não")); // any filled text was "yes"
    }

    @Test
    void eventFactorAndDefaults() {
        assertEquals(1.6, EventsSheetAccess.factor("1,6"));
        assertEquals(1.234, EventsSheetAccess.factor("1.234"));
        assertThrows(SheetException.class, () -> EventsSheetAccess.factor("1,234.5"));
        assertEquals(50.0, EventsSheetAccess.percent(0.0, 50.0)); // 0 took the default
        assertEquals(75.0, EventsSheetAccess.percent(75.0, 50.0));
        assertEquals(1.0, EventsSheetAccess.quantity(0.0)); // a profile item with quantity 0 was 1
        assertEquals(1.0, EventsSheetAccess.quantity(null));
        assertEquals(3.0, EventsSheetAccess.quantity(3.0));
    }

    @Test
    void rowsAreSavedAsTheApiCallingItself() {
        List<String> seen = new ArrayList<>();
        SpreadsheetsServiceTest.FakeSheet sheet = new SpreadsheetsServiceTest.FakeSheet() {
            @Override
            protected SheetModel.Saved save(SheetModel.Context x, SheetModel.Row r) {
                seen.add(x.who().clientIp() + "|" + Credentials.current().clientIp());
                return SheetModel.Saved.CREATED;
            }
        };
        SpreadsheetCatalog catalog = mock(SpreadsheetCatalog.class);
        when(catalog.find("fake")).thenReturn(sheet);
        CredentialsDTO who = new CredentialsDTO(
                1L,
                1L,
                "rh",
                "t",
                "s",
                null,
                false,
                false,
                null,
                Set.of(),
                Roles.forPanelUser(false, false),
                "10.0.0.9");
        String file = Base64.getEncoder().encodeToString("Código\n7\n".getBytes(StandardCharsets.UTF_8));
        new SpreadsheetsService(catalog).importFile("fake", new SpreadsheetDTO.ImportRequest(file, false), who);
        assertEquals(List.of("127.0.0.1|127.0.0.1"), seen);
    }

    @Test
    void mayaAuditStoresTheActionRecords() {
        var navigate = new AiDTO.Action("navigate", "pessoas", "Abri: Pessoas", null, null, null);
        var confirm = new AiDTO.Action("confirm", null, "Cancelar", "POST", "/api/ppe/movements/1/cancel", null);
        assertEquals(List.of(navigate, confirm), EventsSheetAccess.storedActions(List.of(navigate, confirm)));
    }
}
