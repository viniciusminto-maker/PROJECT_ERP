package com.projecterp.ponto.services.ppe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.ppe.CaepiDAO;
import com.projecterp.ponto.exceptions.NotFoundException;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;

/** The CAEPI file reader (no download, no database) and the CA lookup. */
class CaepiServiceTest {
    private final CaepiDAO dao = mock(CaepiDAO.class);
    private final CaepiService service = new CaepiService(dao);

    private static String line(String ca, String date, String description) {
        String[] f = new String[19];
        java.util.Arrays.fill(f, "");
        f[0] = ca;
        f[1] = date;
        f[2] = "VÁLIDO";
        f[5] = "FABRICANTE X";
        f[7] = "LUVA";
        f[8] = description;
        f[18] = "NBR 1";
        return String.join("|", f);
    }

    @Test
    void parseSkipsTheHeaderJoinsBrokenDescriptionsAndKeepsTheLastLineOfACa() {
        String broken = line("0001234", "31/12/2027", "LUVA DE");
        int cut = broken.indexOf("LUVA DE") + "LUVA DE".length();
        String text = "header\r\n"
                + broken.substring(0, cut) + "\n"
                + "VAQUETA" + broken.substring(cut) + "\n"
                + line("555", "01/01/2025", "BOTA") + "\n"
                + line("1234", "30/02/2030", "LUVA NOVA") + "\n"
                + line("abc", "01/01/2025", "SEM CA") + "\n";
        var rows = CaepiService.parse(text);
        assertEquals(2, rows.size());
        assertEquals("1234", rows.get(0).ca()); // first position, last line
        assertEquals("LUVA NOVA", rows.get(0).description());
        assertNull(rows.get(0).validUntil()); // 30/02 is not a date
        assertEquals("555", rows.get(1).ca());
        assertEquals(LocalDate.of(2025, 1, 1), rows.get(1).validUntil());
        assertEquals("NBR 1", rows.get(1).standard());
    }

    @Test
    void aCaRepeatedInALaterLegacyBatchOnlyTakesTheValidityAndStatus() {
        StringBuilder text = new StringBuilder("header\n")
                .append(line("1", "31/12/2027", "PRIMEIRA"))
                .append('\n');
        // fills the first legacy batch (3000 distinct CAs) so the repeated CA falls in the second one
        for (int i = 2; i <= CaepiService.LEGACY_BATCH; i++)
            text.append(line(String.valueOf(1000 + i), "01/01/2030", "OUTRO")).append('\n');
        String later = line("1", "01/06/2031", "SEGUNDA").replace("VÁLIDO", "VENCIDO");
        text.append(later).append('\n').append(line("2", "01/01/2030", "A")).append('\n');
        text.append(line("2", "02/02/2030", "B")).append('\n'); // same batch: the last line wins whole
        var rows = CaepiService.parse(text.toString());
        assertEquals(CaepiService.LEGACY_BATCH + 1, rows.size());
        var first = rows.get(0);
        assertEquals("1", first.ca());
        assertEquals("PRIMEIRA", first.description(), "the legacy ON CONFLICT kept the first batch's fields");
        assertEquals(LocalDate.of(2031, 6, 1), first.validUntil());
        assertEquals("VENCIDO", first.status());
        var two = rows.get(rows.size() - 1);
        assertEquals("B", two.description());
        assertEquals(LocalDate.of(2030, 2, 2), two.validUntil());
    }

    @Test
    void brokenLineIsJoinedWithTheNext() {
        String broken = line("777", "31/12/2027", "LUVA DE");
        int cut = broken.indexOf("LUVA DE") + "LUVA DE".length();
        var rows = CaepiService.parse(
                "header\n" + broken.substring(0, cut) + "\n" + "VAQUETA" + broken.substring(cut) + "\n");
        assertEquals(1, rows.size());
        assertEquals("LUVA DE VAQUETA", rows.get(0).description());
    }

    @Test
    void textOfReadsTheTxtInsideTheZip() throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            z.putNextEntry(new ZipEntry("tgg_export_caepi.txt"));
            z.write("cabeçalho".getBytes(StandardCharsets.UTF_8));
            z.closeEntry();
        }
        assertEquals("cabeçalho", CaepiService.textOf(out.toByteArray()));
    }

    @Test
    void lookupAnswers404OutsideTheRegistry() {
        when(dao.find("123")).thenReturn(null);
        assertThrows(NotFoundException.class, () -> service.lookup("CA 0123"));
        when(dao.find("9"))
                .thenReturn(new CaepiDAO.CaRow(
                        "9", LocalDate.of(2030, 1, 2), "VÁLIDO", "", "F", "", "LUVA", "D", "", "", "", "", ""));
        var r = service.lookup("9");
        assertEquals("2030-01-02", r.ca().validUntil());
        assertEquals("https://consultaca.com/9", r.consultaCaUrl());
    }
}
