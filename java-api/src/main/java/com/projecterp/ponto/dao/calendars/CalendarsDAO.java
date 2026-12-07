package com.projecterp.ponto.dao.calendars;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.CAD_FERIADOS_BASE;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01020;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01130;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01131;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.or;
import static org.jooq.impl.DSL.selectCount;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.calendars.CalendarDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSummaryDTO;
import com.projecterp.ponto.dtos.common.CityDTO;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

/*
 * Holiday calendars (hs_tb_01130), their holidays (hs_tb_01131), cities (hs_tb_01020) and the state/municipal holiday
 * base (cad_feriados_base) of the session's tenant. jOOQ only (TenantDsl); the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
@Slf4j
public class CalendarsDAO {
    /** hs_tb_01130.fk_id_01030: the Saturno user that owns the row; the API writes 1, as before */
    private static final int SATURNO_OWNER = 1;

    private final TenantDsl tenant;

    /** a holiday row: date (time part ignored), yearly flag S/N, type code, description */
    public record HolidayRow(LocalDateTime date, String repeats, String type, String description) {}

    /** a row of the holiday base: E (state) or M (municipal), "mm-dd", description */
    public record BaseHolidayRow(String type, String monthDay, String description) {}

    public List<CalendarSummaryDTO> list() {
        var f = HS_TB_01131.as("f");
        var p = HS_TB_01170.as("p");
        var c = HS_TB_01130.as("c");
        var holidays = field(selectCount().from(f).where(f.CD_COD_01131.eq(c.PK_ID_01130)));
        var people = field(selectCount()
                .from(p)
                .where(p.FK_CALN_HS_TB_01130.eq(c.PK_ID_01130))
                .and(PersonConditions.activePerson(p)));
        return tenant.dsl()
                .select(c.PK_ID_01130, c.CD_COD_01130, c.DS_DESC_01130, holidays, people)
                .from(c)
                .orderBy(c.CD_COD_01130)
                .fetch(r -> new CalendarSummaryDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4().longValue(),
                        r.value5().longValue()));
    }

    public CalendarDTO find(int id) {
        return tenant.dsl()
                .select(HS_TB_01130.PK_ID_01130, HS_TB_01130.CD_COD_01130, HS_TB_01130.DS_DESC_01130)
                .from(HS_TB_01130)
                .where(HS_TB_01130.PK_ID_01130.eq(id))
                .fetchOne(r -> new CalendarDTO(r.value1(), r.value2(), r.value3()));
    }

    public boolean exists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01130, HS_TB_01130.PK_ID_01130.eq(id));
    }

    public List<HolidayRow> holidaysOf(int calendarId) {
        return tenant.dsl()
                .select(
                        HS_TB_01131.DT_DTF_01131,
                        HS_TB_01131.ST_RPF_01131,
                        HS_TB_01131.ST_TPF_01131,
                        HS_TB_01131.DS_DSF_01131)
                .from(HS_TB_01131)
                .where(HS_TB_01131.CD_COD_01131.eq(calendarId))
                .fetch(r -> new HolidayRow(r.value1(), r.value2(), r.value3(), r.value4()));
    }

    public int nextCode() {
        Integer code = tenant.dsl()
                .select(coalesce(max(HS_TB_01130.CD_COD_01130), inline(0)).plus(1))
                .from(HS_TB_01130)
                .fetchOne(0, Integer.class);
        return code == null ? 1 : code;
    }

    public int insert(String description, int code) {
        return tenant.dsl()
                .insertInto(HS_TB_01130)
                .set(HS_TB_01130.FK_ID_01030, SATURNO_OWNER)
                .set(HS_TB_01130.DS_DESC_01130, description)
                .set(HS_TB_01130.CD_COD_01130, code)
                .set(HS_TB_01130.DT_CRIC_01030, currentLocalDateTime())
                .returningResult(HS_TB_01130.PK_ID_01130)
                .fetchOne(HS_TB_01130.PK_ID_01130);
    }

    public void updateDescription(int id, String description) {
        tenant.dsl()
                .update(HS_TB_01130)
                .set(HS_TB_01130.DS_DESC_01130, description)
                .where(HS_TB_01130.PK_ID_01130.eq(id))
                .execute();
    }

    public void deleteHolidays(int calendarId) {
        tenant.dsl()
                .deleteFrom(HS_TB_01131)
                .where(HS_TB_01131.CD_COD_01131.eq(calendarId))
                .execute();
    }

    /** type F (holiday); a yearly holiday has the year 2000 */
    public void insertHoliday(int calendarId, LocalDate date, boolean repeatsYearly, String description) {
        tenant.dsl()
                .insertInto(HS_TB_01131)
                .set(HS_TB_01131.CD_COD_01131, calendarId)
                .set(HS_TB_01131.DT_DTF_01131, date.atStartOfDay())
                .set(HS_TB_01131.ST_RPF_01131, repeatsYearly ? "S" : "N")
                .set(HS_TB_01131.ST_TPF_01131, "F")
                .set(HS_TB_01131.DS_DSF_01131, description)
                .set(HS_TB_01131.DT_CRIC_01031, currentLocalDateTime())
                .execute();
    }

    /* ---------------- cities and the state/municipal holiday base ---------------- */
    public List<CityDTO> cities() {
        return tenant.dsl()
                .select(HS_TB_01020.PK_ID_TB_01020, HS_TB_01020.DS_CID_TB_01020, HS_TB_01020.DS_CIG_TB_01020)
                .from(HS_TB_01020)
                .orderBy(HS_TB_01020.DS_CID_TB_01020)
                .fetch(r -> new CityDTO(r.value1(), r.value2(), r.value3()));
    }

    public CityDTO city(int id) {
        return tenant.dsl()
                .select(HS_TB_01020.PK_ID_TB_01020, HS_TB_01020.DS_CID_TB_01020, HS_TB_01020.DS_CIG_TB_01020)
                .from(HS_TB_01020)
                .where(HS_TB_01020.PK_ID_TB_01020.eq(id))
                .fetchOne(r -> new CityDTO(r.value1(), r.value2(), r.value3()));
    }

    /** state holidays of the UF and the municipal ones of the city (normalized name), by type and day */
    public List<BaseHolidayRow> baseHolidays(String state, String cityKey) {
        var b = CAD_FERIADOS_BASE;
        return tenant.dsl()
                .select(b.TIPO, b.MES_DIA, b.DESCRICAO)
                .from(b)
                .where(b.UF.eq(state))
                .and(or(b.TIPO.eq("E"), b.TIPO.eq("M").and(b.CIDADE_NORM.eq(cityKey))))
                .orderBy(b.TIPO, b.MES_DIA)
                .fetch(r -> new BaseHolidayRow(r.value1(), r.value2(), r.value3()));
    }

    /** keeps a municipal yearly holiday in the city's base; 1 when it was new, 0 when it was already there */
    public int saveMunicipal(String state, String city, String cityKey, String monthDay, String description) {
        var b = CAD_FERIADOS_BASE;
        return tenant.dsl()
                .insertInto(b)
                .set(b.TIPO, "M")
                .set(b.UF, state)
                .set(b.CIDADE, city)
                .set(b.CIDADE_NORM, cityKey)
                .set(b.MES_DIA, monthDay)
                .set(b.DESCRICAO, description)
                .onConflictDoNothing()
                .execute();
    }
}
