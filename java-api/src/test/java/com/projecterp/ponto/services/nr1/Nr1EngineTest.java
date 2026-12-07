package com.projecterp.ponto.services.nr1;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.dtos.nr1.Nr1DayDTO;
import com.projecterp.ponto.dtos.nr1.Nr1TrendDTO;
import com.projecterp.ponto.enums.Nr1TrendState;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The NR-1 ruler: same formulas and edges as before (serenity, day index, bands, trend, consolidation). */
class Nr1EngineTest {
    private static Nr1Engine.Measures neutral(Double smile) {
        return new Nr1Engine.Measures(2.0, 0.1, 0.085, 0.245, 0.29, null, smile, null, null, null, null);
    }

    @Test
    void neutralFaceHasSerenity96AndAFullSmile100() {
        assertEquals(96.0, Nr1Engine.analyze(neutral(0.0)).serenity());
        assertEquals(100.0, Nr1Engine.analyze(neutral(0.08)).serenity());
        assertEquals(96.0, Nr1Engine.analyze(neutral(null)).serenity()); // no smile measure = 0
    }

    @Test
    void wrongRulerOrMissingMeasureIsIncomplete() {
        assertNull(Nr1Engine.analyze(
                new Nr1Engine.Measures(1.0, 0.1, 0.085, 0.245, 0.29, null, 0.0, null, null, null, null)));
        assertNull(Nr1Engine.analyze(
                new Nr1Engine.Measures(2.0, null, 0.085, 0.245, 0.29, null, 0.0, null, null, null, null)));
    }

    @Test
    void dayIndexPullsASingleReadingTowards70AndRewardsStability() {
        assertEquals(87.0, Nr1Engine.dayIndex(List.of(96.0)).index());
        assertEquals(100.0, Nr1Engine.dayIndex(List.of(96.0, 96.0)).index());
        assertEquals(100.0, Nr1Engine.stability(List.of(96.0, 96.0)));
        assertNull(Nr1Engine.stability(List.of(96.0)));
    }

    @Test
    void bands() {
        assertEquals("Favorável", Nr1Engine.band(95.0).label());
        assertEquals("Atenção", Nr1Engine.band(87.0).label());
        assertEquals(3, Nr1Engine.band(50.0).level());
        assertEquals("Muito alto", Nr1Engine.band(null).label());
        assertEquals("Muito alto", Nr1Engine.band(0.0).label());
    }

    private static Nr1DayDTO day(String d, double index) {
        return new Nr1DayDTO(d, index, null, null, null, List.of(), "", "", 0, "", null);
    }

    @Test
    void trendComparesTheLastDaysWithTheOnesBefore() {
        Nr1TrendDTO t = Nr1Engine.trend(List.of(
                day("2026-11-01", 90),
                day("2026-11-02", 90),
                day("2026-11-03", 90),
                day("2026-11-04", 70),
                day("2026-11-05", 70)));
        assertEquals(Nr1TrendState.WORSENING, t.state());
        assertEquals("queda de 20 pontos", t.label());
        assertEquals(2, t.window());
        assertEquals(
                Nr1TrendState.NO_DATA,
                Nr1Engine.trend(List.of(day("2026-11-01", 90))).state());
        assertEquals(
                "ganho de 8.5 pontos",
                Nr1Engine.trend(List.of(day("a", 80), day("b", 80), day("c", 88.5), day("d", 88.5)))
                        .label());
    }

    @Test
    void consolidateGroupsByPersonAndDay() {
        List<Nr1Engine.StoredReading> readings = new ArrayList<>();
        readings.add(stored(7, "2026-11-10T11:00:00.000Z", neutral(0.0)));
        readings.add(stored(7, "2026-11-10T12:00:00.000Z", neutral(0.0)));
        readings.add(stored(7, "2026-11-11T12:00:00.000Z", neutral(0.0)));
        readings.add(stored(0, "2026-11-11T12:00:00.000Z", neutral(0.0))); // no person: ignored
        Map<Integer, Nr1Engine.PersonIndex> out = Nr1Engine.consolidate(readings);
        assertEquals(1, out.size());
        Nr1Engine.PersonIndex p = out.get(7);
        assertNotNull(p);
        assertEquals(2, p.days().size());
        assertEquals(3, p.totalReadings());
        assertEquals("2026-11-11", p.lastDay());
        // day 1: 2 readings (weight 1) index 100; day 2: 1 reading (weight 0.7) index 87
        assertEquals(Nr1Engine.round((100 + 87 * 0.7) / 1.7), p.index());
        assertTrue(p.days().getFirst().readings().size() == 2);
    }

    private static Nr1Engine.StoredReading stored(int person, String when, Nr1Engine.Measures m) {
        return new Nr1Engine.StoredReading(
                "s" + when, person, when, "ponto", null, null, null, null, null, null, null, 1.0, m);
    }
}
