package com.projecterp.ponto.dao.calendars;

import static com.projecterp.ponto.jooq.entities.master.Tables.FERIADOS_API_CACHE;

import com.projecterp.ponto.db.MasterDsl;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** cache of the holidays downloaded from the public APIs, in the master (feriados_api_cache) */
@Repository
@RequiredArgsConstructor
public class HolidaysCacheDAO {
    public static final String BRASIL_API = "BrasilAPI";
    public static final String INVERTEXTO = "Invertexto";

    private final MasterDsl master;

    /** a cached holiday; state "" = national; type as the API sent it */
    public record CachedHoliday(LocalDate date, String name, String state, String source, String type) {}

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public int count() {
        return master.dsl().fetchCount(FERIADOS_API_CACHE);
    }

    /** replaces the national holidays of a year (BrasilAPI) */
    @Transactional(transactionManager = "masterTransactionManager")
    public void replaceNational(int year, List<CachedHoliday> holidays) {
        replace(year, "", BRASIL_API, holidays);
    }

    /** replaces the state holidays of a year and UF (Invertexto) */
    @Transactional(transactionManager = "masterTransactionManager")
    public void replaceState(int year, String state, List<CachedHoliday> holidays) {
        replace(year, state, INVERTEXTO, holidays);
    }

    private void replace(int year, String state, String source, List<CachedHoliday> holidays) {
        var t = FERIADOS_API_CACHE;
        master.dsl()
                .deleteFrom(t)
                .where(t.ANO.eq(year))
                .and(t.UF.eq(state))
                .and(t.ORIGEM.eq(source))
                .execute();
        for (CachedHoliday h : holidays)
            master.dsl()
                    .insertInto(t)
                    .set(t.ANO, year)
                    .set(t.UF, state)
                    .set(t.DATA, h.date())
                    .set(t.NOME, h.name())
                    .set(t.TIPO, h.type())
                    .set(t.ORIGEM, source)
                    .onConflictDoNothing()
                    .execute();
    }

    /** national holidays of the years and the state ones of the UF, by date */
    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<CachedHoliday> suggestions(Collection<Integer> years, String state) {
        var t = FERIADOS_API_CACHE;
        return master.dsl()
                .select(t.DATA, t.NOME, t.UF, t.ORIGEM, t.TIPO)
                .from(t)
                .where(t.ANO.in(years))
                .and(t.UF.eq("").or(t.UF.eq(state)))
                .orderBy(t.DATA)
                .fetch(r -> new CachedHoliday(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }
}
