package com.projecterp.ponto.dao.registrations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01020;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01330;
import static org.jooq.impl.DSL.noCondition;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.common.CityDTO;
import com.projecterp.ponto.enums.RegistrationType;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.springframework.stereotype.Repository;

/*
 * Lookups of the registrations screens in the session's tenant: cities (hs_tb_01020), the active employees that point to
 * a company, schedule, roster or parameter (hs_tb_01170) and the "who uses" list. jOOQ only.
 */
@Repository
@RequiredArgsConstructor
public class RegistrationLookupsDAO {
    /** at most this many cities in a search */
    static final int MAX_CITIES = 50;

    private final TenantDsl tenant;

    /** an active employee that uses a registration: the registration's code and description, payroll, name, CPF */
    public record UsedByRow(
            Integer code, String description, String payroll, String name, String cpfDigits, String company) {}

    /** the registration table of a type: table, key, code, description */
    private record Target(Table<Record> table, Field<Integer> pk, Field<Integer> code, Field<String> description) {}

    /** cities of the state (empty = all) whose name starts with the text (empty = all), up to 50 */
    public List<CityDTO> cities(String state, String nameStart) {
        var c = HS_TB_01020;
        return tenant.dsl()
                .select(c.PK_ID_TB_01020, c.DS_CID_TB_01020, c.DS_CIG_TB_01020)
                .from(c)
                .where(state.isEmpty() ? noCondition() : c.DS_CIG_TB_01020.eq(state))
                .and(nameStart.isEmpty() ? noCondition() : c.DS_CID_TB_01020.likeIgnoreCase(nameStart + "%"))
                .orderBy(c.DS_CID_TB_01020)
                .limit(MAX_CITIES)
                .fetch(r -> new CityDTO(r.value1(), r.value2(), r.value3()));
    }

    /** the column of hs_tb_01170 that points to the registration */
    static Field<Integer> personColumn(RegistrationType type) {
        var p = HS_TB_01170;
        return switch (type) {
            case COMPANY -> p.FK_EMPR_HS_TB_01170;
            case SCHEDULE -> p.FK_HOR_HS_TB_01140;
            case ROSTER -> p.FK_SCAL_HS_TB_01140;
            case PARAMETER -> p.FK_PRD_HS_TB_01120;
        };
    }

    private static Target target(RegistrationType type) {
        return switch (type) {
            case COMPANY ->
                new Target(
                        HS_TB_01050,
                        HS_TB_01050.PK_ID_TB_01050,
                        HS_TB_01050.CD_COD_TB_01050,
                        HS_TB_01050.DS_RZ_TB_01050);
            case SCHEDULE ->
                new Target(HS_TB_01140, HS_TB_01140.PK_ID_01140, HS_TB_01140.CD_CODIGO, HS_TB_01140.DS_DESCRICAO);
            case ROSTER ->
                new Target(
                        HS_TB_01330,
                        HS_TB_01330.PK_ID_TB_01330,
                        HS_TB_01330.CD_COD_TB_01330,
                        HS_TB_01330.DS_DESC_TB_01330);
            case PARAMETER ->
                new Target(HS_TB_01120, HS_TB_01120.PK_ID_01120, HS_TB_01120.CD_COD_01120, HS_TB_01120.DS_DESC_01120);
        };
    }

    /** active (not deleted, not dismissed) employees that point to the registration */
    public int countActiveEmployees(RegistrationType type, int id) {
        var p = HS_TB_01170;
        return tenant.dsl().fetchCount(p, personColumn(type).eq(id).and(PersonConditions.activePerson(p)));
    }

    /** the active employees that use the registration, in the caller's companies (null = all), by name */
    public List<UsedByRow> usedBy(RegistrationType type, int id, Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        var doc = HS_TB_01175;
        var e = HS_TB_01050.as("e");
        Target t = target(type);
        Field<Integer> column = personColumn(type);
        return tenant.dsl()
                .select(
                        t.code(),
                        t.description(),
                        p.NM_CODF_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        PersonConditions.cpfDigits(doc.DS_CPF_NUMERO),
                        e.DS_RZ_TB_01050)
                .from(p)
                .join(t.table())
                .on(t.pk().eq(column))
                .leftJoin(doc)
                .on(doc.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(column.eq(id))
                .and(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new UsedByRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5(), r.value6()));
    }
}
