package com.projecterp.ponto.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The classification of an event by its description, and that the V49 backfill uses the same patterns. */
class EventKindsTest {

    @Test
    void suggestionKindAsTheOldRegexes() {
        assertEquals("absence", EventKinds.suggestion("ATRASO"));
        assertEquals("absence", EventKinds.suggestion("atraso"));
        assertEquals("absence", EventKinds.suggestion("Falta injustificada"));
        assertEquals("absence", EventKinds.suggestion("DÉBITO BH"));
        assertEquals("absence", EventKinds.suggestion("débito bh"));
        assertEquals("absence", EventKinds.suggestion("Debito banco"));
        assertEquals("absence", EventKinds.suggestion("Saída antecipada"));
        assertEquals("absence", EventKinds.suggestion("SAIDA ANTECIPADA"));
        assertEquals("absence", EventKinds.suggestion("SAÍDA ANTECIP."));
        assertEquals("surplus", EventKinds.suggestion("Hora extra 60%"));
        assertEquals("surplus", EventKinds.suggestion("Crédito BH"));
        assertEquals("surplus", EventKinds.suggestion("CRÉDITO"));
        assertEquals("surplus", EventKinds.suggestion("credito"));
        assertEquals("bank", EventKinds.suggestion("Banco de horas"));
        assertEquals("none", EventKinds.suggestion("Horas normais"));
        assertEquals("none", EventKinds.suggestion("Adicional noturno"));
        assertEquals("none", EventKinds.suggestion(""));
        assertEquals("none", EventKinds.suggestion(null));
    }

    @Test
    void suggestionPrecedenceAbsenceThenSurplusThenBank() {
        assertEquals("absence", EventKinds.suggestion("Falta (extra)"));
        assertEquals("absence", EventKinds.suggestion("Débito/Crédito banco"));
        assertEquals("surplus", EventKinds.suggestion("Crédito banco"));
    }

    @Test
    void inconsistencyKindAsTheOldRegexesAndPrecedence() {
        assertEquals("absence", EventKinds.inconsistency("FALTA"));
        assertEquals("absence", EventKinds.inconsistency("falta"));
        assertEquals("late", EventKinds.inconsistency("Atraso"));
        assertEquals("early_leave", EventKinds.inconsistency("Saída antecipada"));
        assertEquals("early_leave", EventKinds.inconsistency("SAÍDA ANTECIPADA"));
        assertEquals("early_leave", EventKinds.inconsistency("saidas antecipadas"));
        assertEquals("none", EventKinds.inconsistency("SAÍDA ANTECIP.")); // as before: the whole word
        assertEquals("none", EventKinds.inconsistency("Hora extra"));
        assertEquals("none", EventKinds.inconsistency(null));
        // precedence: absence, then late, then early leave
        assertEquals("absence", EventKinds.inconsistency("Falta e atraso"));
        assertEquals("late", EventKinds.inconsistency("Atraso / saída antecipada"));
    }

    @Test
    void storedKindWinsAndNullFallsBackToTheDescription() {
        assertEquals("none", EventKinds.suggestion("none", "Atrasos"));
        assertEquals("surplus", EventKinds.suggestion("surplus", "Qualquer"));
        assertEquals("absence", EventKinds.suggestion(null, "Atrasos"));
        assertEquals("absence", EventKinds.suggestion("", "Atrasos"));
        assertEquals("late", EventKinds.inconsistency("late", "Renomeado"));
        assertEquals("late", EventKinds.inconsistency(null, "Atrasos"));
    }

    /** every WHEN of the V49 fill, in order: the pattern after ~* and the value after THEN */
    private static List<String[]> cases(String sql) {
        Matcher m = Pattern.compile(Pattern.quote("WHEN (coalesce(ds_desc_01100, '') COLLATE \"default\") ~* '")
                        + "([^']*)' THEN '([^']*)'")
                .matcher(sql);
        List<String[]> out = new ArrayList<>();
        while (m.find()) out.add(new String[] {m.group(1), m.group(2)});
        return out;
    }

    private static void assertCases(List<String[]> actual, String[]... expected) {
        assertEquals(expected.length, actual.size());
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i][0], actual.get(i)[0], "pattern " + i);
            assertEquals(expected[i][1], actual.get(i)[1], "value " + i);
        }
    }

    @Test
    void migrationBackfillUsesTheSamePatternsAndPrecedence() throws IOException {
        String sql;
        try (InputStream in = EventKindsTest.class.getResourceAsStream("/db/base/V49__event_kinds.sql")) {
            sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        // the first CASE is suggestion_kind, the second inconsistency_kind (the INSERT column order)
        assertTrue(sql.contains("INSERT INTO event_kinds (event_id, suggestion_kind, inconsistency_kind)"));
        // every regex compares with the deterministic collation (ds_desc_01100 is ci_as, which refuses regex)
        assertEquals(6, sql.split("~\\*", -1).length - 1);
        assertCases(
                cases(sql),
                new String[] {EventKinds.RE_ABSENCE, EventKinds.ABSENCE},
                new String[] {EventKinds.RE_SURPLUS, EventKinds.SURPLUS},
                new String[] {EventKinds.RE_DEVIATION, EventKinds.BANK},
                new String[] {EventKinds.RE_INC_ABSENCE, EventKinds.ABSENCE},
                new String[] {EventKinds.RE_INC_LATE, EventKinds.LATE},
                new String[] {EventKinds.RE_INC_EARLY_LEAVE, EventKinds.EARLY_LEAVE});
        assertEquals(2, sql.split("ELSE '" + EventKinds.NONE + "'", -1).length - 1);
    }
}
