package com.projecterp.ponto.dao.registrations;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01020;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.translate;
import static org.jooq.impl.DSL.upper;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.InsertSetMoreStep;
import org.jooq.Record;
import org.jooq.SelectField;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

/*
 * Companies (hs_tb_01050, Saturno table) of the session's tenant, with the city (hs_tb_01020) and the logo (cd_jpg).
 * A deleted company keeps its row (ck_exc_tb_01050 = true). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class CompaniesDAO {
    /** hs_tb_01050.fk_id_tb_01030: the Saturno user that owns the row; the API writes 1 (no API users there, ADR-004) */
    private static final int SATURNO_OWNER = 1;

    private static final String ACCENTED = "ÁÀÂÃÉÊÍÓÔÕÚÇ";
    private static final String PLAIN = "AAAAEEIOOOUC";

    private final TenantDsl tenant;

    /** a company as stored; activeEmployees only in the list */
    public record CompanyRow(
            Integer id,
            Integer code,
            String legalName,
            String tradeName,
            String cnpj,
            String cpf,
            String cei,
            String caepf,
            String cno,
            String stateRegistration,
            String zipCode,
            String address,
            String complement,
            String district,
            Integer cityId,
            String city,
            String state,
            String phone,
            String receiptMessage,
            LocalDateTime periodStart,
            LocalDateTime periodEnd,
            boolean hasLogo,
            Long activeEmployees) {}

    /** the values the screen edits (documents already only digits/letters) */
    public record CompanyValues(
            Integer cityId,
            int code,
            String legalName,
            String tradeName,
            String address,
            String district,
            String complement,
            String phone,
            String zipCode,
            String cnpj,
            String stateRegistration,
            String cpf,
            String cei,
            String receiptMessage,
            LocalDate periodStart,
            LocalDate periodEnd,
            String caepf,
            String cno) {}

    private static Condition notDeleted() {
        return coalesce(HS_TB_01050.CK_EXC_TB_01050, inline(false)).isFalse();
    }

    private static List<SelectField<?>> columns(Field<?> activeEmployees) {
        var e = HS_TB_01050;
        return List.of(
                e.PK_ID_TB_01050,
                e.CD_COD_TB_01050,
                e.DS_RZ_TB_01050,
                e.DS_NM_TB_01050,
                e.DS_CNPJ_TB_01050,
                e.DS_CPF_TB_01050,
                e.DS_CEI_TB_01050,
                e.DS_CAEPF_API,
                e.DS_CNO_API,
                e.DS_IST_TB_01050,
                e.DS_CEP_TB_01050,
                e.DS_END_TB_01050,
                e.DS_CPLE_TB_01050,
                e.DS_BRR_TB_01050,
                e.FK_ID_TB_01020,
                HS_TB_01020.DS_CID_TB_01020,
                HS_TB_01020.DS_CIG_TB_01020,
                e.DS_FON_TB_01050,
                e.DS_TEXTO_DECL,
                e.DT_FCH_INI_TB_01050,
                e.DT_FCH_FIM_TB_0105,
                e.CD_JPG.isNotNull(),
                activeEmployees);
    }

    private static CompanyRow row(Record r) {
        var e = HS_TB_01050;
        Object count = r.get(22);
        return new CompanyRow(
                r.get(e.PK_ID_TB_01050),
                r.get(e.CD_COD_TB_01050),
                r.get(e.DS_RZ_TB_01050),
                r.get(e.DS_NM_TB_01050),
                r.get(e.DS_CNPJ_TB_01050),
                r.get(e.DS_CPF_TB_01050),
                r.get(e.DS_CEI_TB_01050),
                r.get(e.DS_CAEPF_API),
                r.get(e.DS_CNO_API),
                r.get(e.DS_IST_TB_01050),
                r.get(e.DS_CEP_TB_01050),
                r.get(e.DS_END_TB_01050),
                r.get(e.DS_CPLE_TB_01050),
                r.get(e.DS_BRR_TB_01050),
                r.get(e.FK_ID_TB_01020),
                r.get(HS_TB_01020.DS_CID_TB_01020),
                r.get(HS_TB_01020.DS_CIG_TB_01020),
                r.get(e.DS_FON_TB_01050),
                r.get(e.DS_TEXTO_DECL),
                r.get(e.DT_FCH_INI_TB_01050),
                r.get(e.DT_FCH_FIM_TB_0105),
                Boolean.TRUE.equals(r.get(21, Boolean.class)),
                count instanceof Number n ? n.longValue() : null);
    }

    /** the companies not deleted, in the caller's companies (null = all), with their active employees, by code */
    public List<CompanyRow> list(Collection<Integer> companyIds) {
        var e = HS_TB_01050;
        var p = HS_TB_01170;
        Field<Integer> people = field(selectCount()
                .from(p)
                .where(p.FK_EMPR_HS_TB_01170.eq(e.PK_ID_TB_01050))
                .and(PersonConditions.activePerson(p)));
        return tenant.dsl()
                .select(columns(people))
                .from(e)
                .leftJoin(HS_TB_01020)
                .on(HS_TB_01020.PK_ID_TB_01020.eq(e.FK_ID_TB_01020))
                .where(notDeleted())
                .and(companyIds == null ? noCondition() : e.PK_ID_TB_01050.in(companyIds))
                .orderBy(e.CD_COD_TB_01050)
                .fetch(CompaniesDAO::row);
    }

    /** a company (deleted or not); null when there is none */
    public CompanyRow find(int id) {
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(columns(inline((Long) null)))
                .from(e)
                .leftJoin(HS_TB_01020)
                .on(HS_TB_01020.PK_ID_TB_01020.eq(e.FK_ID_TB_01020))
                .where(e.PK_ID_TB_01050.eq(id))
                .fetchOne(CompaniesDAO::row);
    }

    public boolean exists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01050, HS_TB_01050.PK_ID_TB_01050.eq(id));
    }

    /** the logo bytes; null when the company has none (or does not exist) */
    public byte[] logo(int id) {
        return tenant.dsl()
                .select(HS_TB_01050.CD_JPG)
                .from(HS_TB_01050)
                .where(HS_TB_01050.PK_ID_TB_01050.eq(id))
                .fetchOne(HS_TB_01050.CD_JPG);
    }

    /** another company not deleted with this code */
    public boolean codeInUse(int code, int exceptId) {
        var e = HS_TB_01050;
        return tenant.dsl()
                .fetchExists(e, e.CD_COD_TB_01050.eq(code).and(notDeleted()).and(e.PK_ID_TB_01050.ne(exceptId)));
    }

    /** the city of the state with this name, accents ignored; null when there is none */
    public Integer cityIdByName(String state, String name) {
        var c = HS_TB_01020;
        return tenant.dsl()
                .select(c.PK_ID_TB_01020)
                .from(c)
                .where(c.DS_CIG_TB_01020.eq(state))
                .and(translate(upper(c.DS_CID_TB_01020), inline(ACCENTED), inline(PLAIN))
                        .eq(translate(upper(val(name)), inline(ACCENTED), inline(PLAIN))))
                .limit(1)
                .fetchOne(c.PK_ID_TB_01020);
    }

    /** "code – name" of the other companies not deleted with the same CNPJ (cnpj=true) or CPF, by code */
    public List<String> sameDocument(boolean cnpj, int exceptId, String document) {
        var e = HS_TB_01050;
        Field<String> column = cnpj ? e.DS_CNPJ_TB_01050 : e.DS_CPF_TB_01050;
        Field<String> normalized = upper(DSL.regexpReplaceAll(
                coalesce(column, inline("")).collate(DSL.collation(DSL.quotedName("C"))), "[^0-9A-Za-z]", ""));
        return tenant.dsl()
                .select(e.CD_COD_TB_01050, e.DS_RZ_TB_01050)
                .from(e)
                .where(notDeleted())
                .and(e.PK_ID_TB_01050.ne(exceptId))
                .and(normalized.eq(document))
                .orderBy(e.CD_COD_TB_01050)
                .fetch(r -> r.value1() + " – " + r.value2());
    }

    /** a new company with the period and the logo; the blank Saturno fields as the system always wrote them */
    public int insert(CompanyValues v, byte[] logo) {
        var e = HS_TB_01050;
        LocalDateTime start = v.periodStart().atStartOfDay();
        LocalDateTime end = v.periodEnd().atStartOfDay();
        InsertSetMoreStep<Record> insert = tenant.dsl()
                .insertInto(e)
                .set(e.FK_ID_TB_01020, v.cityId())
                .set(e.FK_ID_TB_01030, SATURNO_OWNER)
                .set(e.CK_EXF_TB_01050, true)
                .set(e.DT_FCH_INI_TB_01050, start)
                .set(e.DT_FCH_FIM_TB_0105, end)
                .set(e.DT_WEB_INI_TB_01050, start)
                .set(e.DT_WEB_FIM_TB_01050, end)
                .set(e.CK_EXC_TB_01050, false)
                .set(e.DT_CRI_TB_01050, currentLocalDateTime())
                .set(e.CD_JPG, logo)
                .set(e.DS_CAEPF_API, v.caepf())
                .set(e.DS_CNO_API, v.cno());
        for (Field<String> blank : List.of(
                e.DS_DIMEP_P1_TB_01050,
                e.DS_DIMEP_P2_TB_01050,
                e.DS_DIMEP_P3_TB_01050,
                e.DS_DIMEP_P4_TB_01050,
                e.DS_DIMEP_P5_TB_01050,
                e.DS_DIMEP_P6_TB_01050,
                e.DS_DIMEP_P7_TB_01050,
                e.DS_DIMEP_P8_TB_01050,
                e.DS_DIMEP_M1_TB_01050,
                e.DS_DIMEP_M2_TB_01050,
                e.DS_DIMEP_M3_TB_01050,
                e.DS_DIMEP_M4_TB_01050,
                e.DS_DIMEP_M5_TB_01050,
                e.DS_DIMEP_M6_TB_01050,
                e.DS_DIMEP_M7_TB_01050,
                e.DS_DIMEP_M8_TB_01050,
                e.DS_ZPM_L1_TB_01050,
                e.DS_ZPM_L2_TB_01050)) insert = insert.set(blank, "");
        return editable(insert, v).returningResult(e.PK_ID_TB_01050).fetchOne(e.PK_ID_TB_01050);
    }

    private static InsertSetMoreStep<Record> editable(InsertSetMoreStep<Record> insert, CompanyValues v) {
        var e = HS_TB_01050;
        return insert.set(e.CD_COD_TB_01050, v.code())
                .set(e.DS_RZ_TB_01050, v.legalName())
                .set(e.DS_NM_TB_01050, v.tradeName())
                .set(e.DS_END_TB_01050, v.address())
                .set(e.DS_BRR_TB_01050, v.district())
                .set(e.DS_CPLE_TB_01050, v.complement())
                .set(e.DS_FON_TB_01050, v.phone())
                .set(e.DS_CEP_TB_01050, v.zipCode())
                .set(e.DS_CNPJ_TB_01050, v.cnpj())
                .set(e.DS_IST_TB_01050, v.stateRegistration())
                .set(e.DS_CPF_TB_01050, v.cpf())
                .set(e.DS_CEI_TB_01050, v.cei())
                .set(e.DS_TEXTO_DECL, v.receiptMessage());
    }

    /** saves what the screen edits; an empty period date keeps the stored one */
    public void update(int id, CompanyValues v) {
        var e = HS_TB_01050;
        tenant.dsl()
                .update(e)
                .set(e.FK_ID_TB_01020, v.cityId())
                .set(e.CD_COD_TB_01050, v.code())
                .set(e.DS_RZ_TB_01050, v.legalName())
                .set(e.DS_NM_TB_01050, v.tradeName())
                .set(e.DS_END_TB_01050, v.address())
                .set(e.DS_BRR_TB_01050, v.district())
                .set(e.DS_CPLE_TB_01050, v.complement())
                .set(e.DS_FON_TB_01050, v.phone())
                .set(e.DS_CEP_TB_01050, v.zipCode())
                .set(e.DS_CNPJ_TB_01050, v.cnpj())
                .set(e.DS_IST_TB_01050, v.stateRegistration())
                .set(e.DS_CPF_TB_01050, v.cpf())
                .set(e.DS_CEI_TB_01050, v.cei())
                .set(e.DS_TEXTO_DECL, v.receiptMessage())
                .set(e.DS_CAEPF_API, v.caepf())
                .set(e.DS_CNO_API, v.cno())
                .set(
                        e.DT_FCH_INI_TB_01050,
                        v.periodStart() == null
                                ? e.DT_FCH_INI_TB_01050
                                : val(v.periodStart().atStartOfDay()))
                .set(
                        e.DT_FCH_FIM_TB_0105,
                        v.periodEnd() == null
                                ? e.DT_FCH_FIM_TB_0105
                                : val(v.periodEnd().atStartOfDay()))
                .where(e.PK_ID_TB_01050.eq(id))
                .execute();
    }

    /** a new logo (null = none) */
    public void updateLogo(int id, byte[] logo) {
        tenant.dsl()
                .update(HS_TB_01050)
                .set(HS_TB_01050.CD_JPG, logo)
                .where(HS_TB_01050.PK_ID_TB_01050.eq(id))
                .execute();
    }

    /** the company leaves the lists (the row stays) */
    public void markDeleted(int id) {
        tenant.dsl()
                .update(HS_TB_01050)
                .set(HS_TB_01050.CK_EXC_TB_01050, true)
                .where(HS_TB_01050.PK_ID_TB_01050.eq(id))
                .execute();
    }
}
