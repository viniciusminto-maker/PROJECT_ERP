package com.projecterp.ponto.dao.persons;

import static com.projecterp.ponto.dao.conditions.PersonConditions.personKey;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01010;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01011;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01020;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01080;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01090;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01120;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01130;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01140;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01150;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01400;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.nullif;
import static org.jooq.impl.DSL.percentileCont;
import static org.jooq.impl.DSL.replace;
import static org.jooq.impl.DSL.right;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.upper;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.persons.PersonListItemDTO;
import com.projecterp.ponto.dtos.persons.PersonSearchResultDTO;
import com.projecterp.ponto.jooq.entities.tenant.tables.HsTb_01050;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.SortField;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Persons of the session's tenant: hs_tb_01170 (registration), hs_tb_01175 (documents and contact) and the face photo
 * in faces (keyed by the person id as text). jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class PersonsDAO {
    private final TenantDsl tenant;

    /* ---------------- rows ---------------- */

    /** another active record of a CPF: cpfDigits = all the stored digits (12 with the double-link number) */
    public record CpfOwnerRow(
            Integer id, String name, Long badge, String company, boolean dualLink, String cpfDigits) {}

    /** the record of a person for the edit form (codes of the linked registrations) */
    public record PersonEditRow(
            Integer id,
            Long badge,
            String payrollCode,
            Long pis,
            String name,
            LocalDateTime admission,
            BigDecimal salary,
            Integer monthlyMinutes,
            Integer category,
            Object companyCode,
            Object departmentCode,
            Object costCenterCode,
            Object jobTitleCode,
            Object scheduleCode,
            Object parameterCode,
            Object calendarCode,
            Object lateToleranceCode,
            Object overtimeToleranceCode,
            Object locationCode,
            LocalDateTime birth,
            String cpf,
            String sex,
            String phoneAreaCode,
            String phone,
            String mobileAreaCode,
            String mobile,
            String email,
            Boolean unhealthy,
            Boolean hazardous,
            boolean dualLink) {}

    /** what is written in hs_tb_01170 (ids of the linked registrations already resolved) */
    public record PersonWrite(
            Long badge,
            String payrollCode,
            Long pis,
            String name,
            Integer companyId,
            Integer departmentId,
            Integer costCenterId,
            Integer jobTitleId,
            Integer scheduleId,
            Integer parameterId,
            Integer calendarId,
            Integer lateToleranceId,
            Integer overtimeToleranceId,
            Integer locationId,
            LocalDate admission,
            BigDecimal salary,
            int monthlyMinutes,
            int category) {}

    /** what is written in hs_tb_01175 */
    public record DocumentsWrite(
            String cpfDigits,
            String sex,
            LocalDate birth,
            String phoneAreaCode,
            String phone,
            String mobileAreaCode,
            String mobile,
            String email,
            boolean unhealthy,
            boolean hazardous) {}

    /** a candidate of the text search: id, name, badge, payroll code, stored CPF */
    public record SearchCandidate(Integer id, String name, Long badge, String payrollCode, String cpf) {}

    /** filters of the person list */
    public record ListFilter(Collection<Integer> companyIds, String status, String face) {}

    /** an active record of a CPF for the app */
    public record ActiveCpfRow(
            Integer id,
            String name,
            String payrollCode,
            Long badge,
            String company,
            String jobTitle,
            String cnpj,
            String cpfDigits) {}

    /* ---------------- expressions ---------------- */

    /** COALESCE(NULLIF(trade name,''), corporate name) */
    private static Field<String> companyName(HsTb_01050 e) {
        return coalesce(nullif(e.DS_NM_TB_01050, inline("")), e.DS_RZ_TB_01050);
    }

    /** the stored CPF without ',' '.' '-' (the list and the search show it like this) */
    private static Field<String> cpfPlain(Field<String> cpf) {
        return replace(
                replace(replace(cpf, inline(","), inline("")), inline("."), inline("")), inline("-"), inline(""));
    }

    /* ---------------- CPF and double link ---------------- */

    /** the OTHER active records whose CPF key (last 11 digits) is this one, by id */
    public List<CpfOwnerRow> othersWithCpf(String cpfKey, int excludeId) {
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        companyName(e),
                        coalesce(p.CK_DPLV_HS_TB_01170, inline(false)),
                        PersonConditions.cpfDigits(d.DS_CPF_NUMERO))
                .from(p)
                .join(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.ne(excludeId))
                .and(PersonConditions.activePerson(p))
                .and(PersonConditions.cpfKey(d.DS_CPF_NUMERO).eq(cpfKey))
                .orderBy(p.PK_ID_HS_TB_01170)
                .fetch(r -> new CpfOwnerRow(
                        r.value1(), r.value2(), r.value3(), r.value4(), Boolean.TRUE.equals(r.value5()), r.value6()));
    }

    /** the name of another person (not deleted) with this badge; null when it is free */
    public String badgeOwner(long badge, int excludeId) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.DS_NOME_HS_TB_01170)
                .from(p)
                .where(p.NM_CODCH_HS_TB_01170.eq(badge))
                .and(p.PK_ID_HS_TB_01170.ne(excludeId))
                .and(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .limit(1)
                .fetchOne(p.DS_NOME_HS_TB_01170);
    }

    /** another active record already using this full CPF value (double-link number + CPF) */
    public CpfOwnerRow linkInUse(String cpfDigits, int excludeId) {
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170)
                .from(p)
                .join(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(p.PK_ID_HS_TB_01170.ne(excludeId))
                .and(PersonConditions.activePerson(p))
                .and(PersonConditions.cpfDigits(d.DS_CPF_NUMERO).eq(cpfDigits))
                .limit(1)
                .fetchOne(r -> new CpfOwnerRow(r.value1(), r.value2(), r.value3(), null, true, cpfDigits));
    }

    public void setDualLink(int id, boolean dualLink) {
        tenant.dsl()
                .update(HS_TB_01170)
                .set(HS_TB_01170.CK_DPLV_HS_TB_01170, dualLink)
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(id))
                .execute();
    }

    /* ---------------- registration ---------------- */

    public boolean personExists(int id) {
        return tenant.dsl().fetchExists(HS_TB_01170, HS_TB_01170.PK_ID_HS_TB_01170.eq(id));
    }

    /** a new person; the base of days off, holidays, vacations and leaves is the monthly base / 30 */
    public int insert(PersonWrite w) {
        var p = HS_TB_01170;
        int dayBase = Math.round(w.monthlyMinutes() / 30f);
        return tenant.dsl()
                .insertInto(p)
                .set(p.NM_CODCH_HS_TB_01170, w.badge())
                .set(p.NM_CODF_HS_TB_01170, w.payrollCode())
                .set(p.NM_PIS_HS_TB_01170, w.pis())
                .set(p.DS_NOME_HS_TB_01170, w.name())
                .set(p.FK_EMPR_HS_TB_01170, w.companyId())
                .set(p.FK_DPT_HS_TB_01170, w.departmentId())
                .set(p.FK_CTRC_HS_TB_01170, w.costCenterId())
                .set(p.FK_CARG_HS_TB_01170, w.jobTitleId())
                .set(p.FK_HOR_HS_TB_01140, w.scheduleId())
                .set(p.FK_PRD_HS_TB_01120, w.parameterId())
                .set(p.FK_CALN_HS_TB_01130, w.calendarId())
                .set(p.FK_TATR_HS_TB_01190, w.lateToleranceId())
                .set(p.FK_THEX_HS_TB_01180, w.overtimeToleranceId())
                .set(p.FK_LOCALIZACAO_TB_01400, w.locationId())
                .set(p.DT_ADMS_HS_TB_01170, w.admission().atStartOfDay())
                .set(p.VL_SAL_HS_TB_01170, w.salary())
                .set(p.CD_BASE_HORASMES, w.monthlyMinutes())
                .set(p.CD_BASE_FOLGA, dayBase)
                .set(p.CD_BASE_FERIADO, dayBase)
                .set(p.CD_BASE_FERIAS, dayBase)
                .set(p.CD_BASE_AFASTAMENTO, dayBase)
                .set(p.CD_INT_VAL_TB_01170, 0)
                .set(p.CD_TIP_CATG_TB_01170, w.category())
                .set(p.CD_TIP_ADCN_TB_01170, 0)
                .set(p.CD_VAL_ADCN_TB_01170, 0)
                .set(p.CK_FERIADO_DIANORMAL, false)
                .set(p.CK_HORAEXTRA_REFEICAO, false)
                .set(p.CK_PREASSINALADO_REFEICAO, false)
                .set(p.NM_SEM_PIS_HS_TB_01170, w.pis() == null)
                .set(p.DT_CRIACAO, currentLocalDateTime())
                .returningResult(p.PK_ID_HS_TB_01170)
                .fetchOne(p.PK_ID_HS_TB_01170);
    }

    /** saves the registration (the schedule is not changed here: it changes through the workday) */
    public void update(int id, PersonWrite w) {
        var p = HS_TB_01170;
        tenant.dsl()
                .update(p)
                .set(p.NM_CODCH_HS_TB_01170, w.badge())
                .set(p.NM_CODF_HS_TB_01170, w.payrollCode())
                .set(p.NM_PIS_HS_TB_01170, w.pis())
                .set(p.NM_SEM_PIS_HS_TB_01170, w.pis() == null)
                .set(p.DS_NOME_HS_TB_01170, w.name())
                .set(p.FK_EMPR_HS_TB_01170, w.companyId())
                .set(p.FK_DPT_HS_TB_01170, w.departmentId())
                .set(p.FK_CTRC_HS_TB_01170, w.costCenterId())
                .set(p.FK_CARG_HS_TB_01170, w.jobTitleId())
                .set(p.FK_PRD_HS_TB_01120, w.parameterId())
                .set(p.FK_CALN_HS_TB_01130, w.calendarId())
                .set(p.FK_TATR_HS_TB_01190, w.lateToleranceId())
                .set(p.FK_THEX_HS_TB_01180, w.overtimeToleranceId())
                .set(p.FK_LOCALIZACAO_TB_01400, w.locationId())
                .set(p.DT_ADMS_HS_TB_01170, w.admission().atStartOfDay())
                .set(p.VL_SAL_HS_TB_01170, w.salary())
                .set(p.CD_BASE_HORASMES, w.monthlyMinutes())
                .set(p.CD_TIP_CATG_TB_01170, w.category())
                .where(p.PK_ID_HS_TB_01170.eq(id))
                .execute();
    }

    public boolean hasDocuments(int id) {
        return tenant.dsl().fetchExists(HS_TB_01175, HS_TB_01175.FK_ID_TB_01170.eq(id));
    }

    public void updateDocuments(int id, DocumentsWrite w) {
        var d = HS_TB_01175;
        tenant.dsl()
                .update(d)
                .set(d.DS_CPF_NUMERO, w.cpfDigits())
                .set(d.CD_SEXO, w.sex())
                .set(d.DT_NASCIMENTO, w.birth() == null ? null : w.birth().atStartOfDay())
                .set(d.DS_DDD_TELEFONE, w.phoneAreaCode())
                .set(d.DS_TELEFONE, w.phone())
                .set(d.DS_DDD_CELELULAR, w.mobileAreaCode())
                .set(d.DS_CELULAR, w.mobile())
                .set(d.DS_EMAIL, w.email())
                .set(d.CK_INSALUBRIDADE, w.unhealthy())
                .set(d.CK_PERICULOSIDADE, w.hazardous())
                .where(d.FK_ID_TB_01170.eq(id))
                .execute();
    }

    /**
     * the documents row of a new person, with the Saturno defaults: city = the company's city (or the first city),
     * first state and first nationality, nickname = the first name (up to 30)
     */
    public void insertDocuments(int id, DocumentsWrite w, String nickname) {
        var d = HS_TB_01175;
        var dsl = tenant.dsl();
        Integer companyCity = dsl.select(HS_TB_01050.FK_ID_TB_01020)
                .from(HS_TB_01170)
                .join(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(HS_TB_01170.FK_EMPR_HS_TB_01170))
                .where(HS_TB_01170.PK_ID_HS_TB_01170.eq(id))
                .fetchOne(HS_TB_01050.FK_ID_TB_01020);
        Integer city = companyCity != null
                ? companyCity
                : dsl.select(min(HS_TB_01020.PK_ID_TB_01020)).from(HS_TB_01020).fetchOne(0, Integer.class);
        Integer state =
                dsl.select(min(HS_TB_01010.PK_ID_TB_01010)).from(HS_TB_01010).fetchOne(0, Integer.class);
        Integer nationality =
                dsl.select(min(HS_TB_01011.PK_ID_TB_01011)).from(HS_TB_01011).fetchOne(0, Integer.class);
        dsl.insertInto(d)
                .set(d.FK_ID_TB_01170, id)
                .set(d.DT_NASCIMENTO, w.birth() == null ? null : w.birth().atStartOfDay())
                .set(d.DS_RG_NUMERO, "")
                .set(d.DS_RG_ORGAOEMISSOR, "")
                .set(d.DS_CPF_NUMERO, w.cpfDigits())
                .set(d.DS_CNH_NUMERO, "")
                .set(d.CD_CNH_CATEGORIA, 0)
                .set(d.DS_CARTEIRA_NUMERO, "")
                .set(d.DS_CARTEIRA_SERIE, "")
                .set(d.DS_CARTEIRA_UF_TB_01010, state)
                .set(d.CD_SEXO, w.sex())
                .set(d.CD_ESTADOCIVIL, 0)
                .set(d.CD_ESCOLARIDADE, 0)
                .set(d.CD_RACACOR, 0)
                .set(d.FK_NACIONALDADE_TB_01011, nationality)
                .set(d.FK_NATURALIDADE_TB_01011, city)
                .set(d.DS_APELIDO, nickname)
                .set(d.DS_NOME_PAI, "")
                .set(d.DS_NOME_MAE, "")
                .set(d.CK_PORTADORNECESSIDADE, false)
                .set(d.DS_ENDERECO, "")
                .set(d.DS_BAIRRO, "")
                .set(d.DS_COMPLEMENTO, "")
                .set(d.DS_CEP, "")
                .set(d.FK_CIDADE_TB_01020, city)
                .set(d.DS_DDD_TELEFONE, w.phoneAreaCode())
                .set(d.DS_TELEFONE, w.phone())
                .set(d.DS_DDD_CELELULAR, w.mobileAreaCode())
                .set(d.DS_CELULAR, w.mobile())
                .set(d.DS_EMAIL, w.email())
                .set(d.DS_OBS, "")
                .set(d.CD_TIPO_ADMISSAO, 0)
                .set(d.CK_INSALUBRIDADE, w.unhealthy())
                .set(d.NM_PINSALUBRIDADE_VALOR, BigDecimal.ZERO)
                .set(d.CK_PERICULOSIDADE, w.hazardous())
                .set(d.NM_PERICULOSIDADE_VALOR, BigDecimal.ZERO)
                .set(d.NM_QUEBRACAIXA, BigDecimal.ZERO)
                .set(d.CD_TIPO_CONTRIBUCAO, 0)
                .set(d.CK_HABILITA_REC_FACIAL, true)
                .set(d.DT_CRIACAO, currentLocalDateTime())
                .execute();
    }

    /** the person for the edit form; null when the id does not exist */
    public PersonEditRow forEdit(int id) {
        var p = HS_TB_01170;
        var f2 = HS_TB_01175;
        var emp = HS_TB_01050;
        var dep = HS_TB_01060;
        var cc = HS_TB_01150;
        var car = HS_TB_01160;
        var hor = HS_TB_01140;
        var par = HS_TB_01120;
        var cal = HS_TB_01130;
        var tat = HS_TB_01090;
        var thex = HS_TB_01080;
        var loc = HS_TB_01400;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        p.NM_PIS_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.DT_ADMS_HS_TB_01170,
                        p.VL_SAL_HS_TB_01170,
                        p.CD_BASE_HORASMES,
                        coalesce(p.CD_TIP_CATG_TB_01170, inline(0)),
                        emp.CD_COD_TB_01050,
                        dep.CD_COD_TB_01060,
                        cc.CD_COD_01150,
                        car.CD_COD_01160,
                        hor.CD_CODIGO,
                        par.CD_COD_01120,
                        cal.CD_COD_01130,
                        tat.CD_COD_01090,
                        thex.CD_COD_01080,
                        loc.CD_CODIGO,
                        f2.DT_NASCIMENTO,
                        replace(
                                replace(replace(f2.DS_CPF_NUMERO, inline("."), inline("")), inline("-"), inline("")),
                                inline(","),
                                inline("")))
                .select(
                        f2.CD_SEXO,
                        f2.DS_DDD_TELEFONE,
                        f2.DS_TELEFONE,
                        f2.DS_DDD_CELELULAR,
                        f2.DS_CELULAR,
                        f2.DS_EMAIL,
                        f2.CK_INSALUBRIDADE,
                        f2.CK_PERICULOSIDADE,
                        coalesce(p.CK_DPLV_HS_TB_01170, inline(false)))
                .from(p)
                .leftJoin(f2)
                .on(f2.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(emp)
                .on(emp.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(dep)
                .on(dep.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .leftJoin(cc)
                .on(cc.PK_ID_01150.eq(p.FK_CTRC_HS_TB_01170))
                .leftJoin(car)
                .on(car.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .leftJoin(hor)
                .on(hor.PK_ID_01140.eq(p.FK_HOR_HS_TB_01140))
                .leftJoin(par)
                .on(par.PK_ID_01120.eq(p.FK_PRD_HS_TB_01120))
                .leftJoin(cal)
                .on(cal.PK_ID_01130.eq(p.FK_CALN_HS_TB_01130))
                .leftJoin(tat)
                .on(tat.PK_ID_01090.eq(p.FK_TATR_HS_TB_01190))
                .leftJoin(thex)
                .on(thex.PK_ID_01080.eq(p.FK_THEX_HS_TB_01180))
                .leftJoin(loc)
                .on(loc.PK_ID_TB_01400.eq(p.FK_LOCALIZACAO_TB_01400))
                .where(p.PK_ID_HS_TB_01170.eq(id))
                .fetchOne(r -> new PersonEditRow(
                        r.get(p.PK_ID_HS_TB_01170),
                        r.get(p.NM_CODCH_HS_TB_01170),
                        r.get(p.NM_CODF_HS_TB_01170),
                        r.get(p.NM_PIS_HS_TB_01170),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(p.DT_ADMS_HS_TB_01170),
                        r.get(p.VL_SAL_HS_TB_01170),
                        r.get(p.CD_BASE_HORASMES),
                        r.get(8, Integer.class),
                        r.get(emp.CD_COD_TB_01050),
                        r.get(dep.CD_COD_TB_01060),
                        r.get(cc.CD_COD_01150),
                        r.get(car.CD_COD_01160),
                        r.get(hor.CD_CODIGO),
                        r.get(par.CD_COD_01120),
                        r.get(cal.CD_COD_01130),
                        r.get(tat.CD_COD_01090),
                        r.get(thex.CD_COD_01080),
                        r.get(loc.CD_CODIGO),
                        r.get(f2.DT_NASCIMENTO),
                        r.get(20, String.class),
                        r.get(f2.CD_SEXO),
                        r.get(f2.DS_DDD_TELEFONE),
                        r.get(f2.DS_TELEFONE),
                        r.get(f2.DS_DDD_CELELULAR),
                        r.get(f2.DS_CELULAR),
                        r.get(f2.DS_EMAIL),
                        r.get(f2.CK_INSALUBRIDADE),
                        r.get(f2.CK_PERICULOSIDADE),
                        Boolean.TRUE.equals(r.get(29, Boolean.class))));
    }

    /* ---------------- face photo (table faces) ---------------- */

    /** saves the photo and descriptors (UPDATE when the person already has a row, else INSERT) */
    public void saveFace(int id, String imageBase64, String descriptorJson, Integer registrationSamples) {
        String key = String.valueOf(id);
        var dsl = tenant.dsl();
        if (dsl.fetchExists(FACES, FACES.FK_ID_HS_TB_01170.eq(key)))
            dsl.update(FACES)
                    .set(FACES.IMG_BS_64, imageBase64)
                    .set(FACES.FACE_DESCRIPTOR, descriptorJson)
                    .set(FACES.DT_CADASTRO, currentLocalDateTime())
                    .set(FACES.NM_AMOSTRAS_BASE, registrationSamples)
                    .where(FACES.FK_ID_HS_TB_01170.eq(key))
                    .execute();
        else
            dsl.insertInto(FACES)
                    .set(FACES.FK_ID_HS_TB_01170, key)
                    .set(FACES.IMG_BS_64, imageBase64)
                    .set(FACES.FACE_DESCRIPTOR, descriptorJson)
                    .set(FACES.DT_CADASTRO, currentLocalDateTime())
                    .set(FACES.NM_AMOSTRAS_BASE, registrationSamples)
                    .execute();
    }

    /** the stored photo (base64, maybe with "data:"); null when there is none */
    public String facePhoto(int id) {
        return tenant.dsl()
                .select(FACES.IMG_BS_64)
                .from(FACES)
                .where(FACES.FK_ID_HS_TB_01170.eq(String.valueOf(id)))
                .limit(1)
                .fetchOne(FACES.IMG_BS_64);
    }

    /** clears the photo and descriptors; the number of rows changed */
    public int removeFace(int id) {
        return tenant.dsl()
                .update(FACES)
                .set(FACES.IMG_BS_64, (String) null)
                .set(FACES.FACE_DESCRIPTOR, (String) null)
                .set(FACES.DT_CADASTRO, currentLocalDateTime())
                .where(FACES.FK_ID_HS_TB_01170.eq(String.valueOf(id)))
                .execute();
    }

    /* ---------------- list and search ---------------- */

    private static Condition listWhere(ListFilter f) {
        var p = HS_TB_01170;
        Condition c = coalesce(p.CK_EXCL_01170, inline(false)).isFalse();
        c = c.and(PersonConditions.companyScope(p, f.companyIds()));
        if ("active".equals(f.status()))
            c = c.and(coalesce(p.CK_DESL_01170, inline(false)).isFalse());
        if ("dismissed".equals(f.status()))
            c = c.and(coalesce(p.CK_DESL_01170, inline(false)).isTrue());
        var fx = FACES.as("fx");
        Condition hasFace = exists(selectOne()
                .from(fx)
                .where(fx.FK_ID_HS_TB_01170.eq(personKey(p.PK_ID_HS_TB_01170)))
                .and(fx.FACE_DESCRIPTOR.isNotNull()));
        if ("with".equals(f.face())) c = c.and(hasFace);
        if ("without".equals(f.face())) c = c.and(hasFace.not());
        return c;
    }

    /** the candidates of a text search (every person the filters reach) */
    public List<SearchCandidate> searchCandidates(ListFilter f) {
        var p = HS_TB_01170;
        var f2 = HS_TB_01175;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        f2.DS_CPF_NUMERO)
                .from(p)
                .leftJoin(f2)
                .on(f2.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .where(listWhere(f))
                .fetch(r -> new SearchCandidate(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    public int countPersons(ListFilter f) {
        return tenant.dsl().fetchCount(HS_TB_01170, listWhere(f));
    }

    /** sortable columns of the list (anything else = by name / by relevance) */
    private static Field<?> sortColumn(String sort) {
        var p = HS_TB_01170;
        return switch (sort) {
            case "id" -> p.PK_ID_HS_TB_01170;
            case "name" -> p.DS_NOME_HS_TB_01170;
            case "badge" -> p.NM_CODCH_HS_TB_01170;
            case "cpf" -> cpfPlain(HS_TB_01175.DS_CPF_NUMERO);
            case "company" -> HS_TB_01050.DS_RZ_TB_01050;
            case "department" -> HS_TB_01060.DS_DES_TB_01060;
            case "jobTitle" -> HS_TB_01160.DS_DESC_01160;
            case "admissionDate" -> p.DT_ADMS_HS_TB_01170;
            case "dismissed" -> coalesce(p.CK_DESL_01170, inline(false));
            case "face" -> field(FACES.FACE_DESCRIPTOR.isNotNull());
            default -> null;
        };
    }

    public static boolean isSortable(String sort) {
        return sort != null && sortColumn(sort) != null;
    }

    /**
     * a page of the list. ids != null limits it to those persons (text search); sort = a sortable column (or null: by
     * name)
     */
    public List<PersonListItemDTO> page(
            ListFilter f, Collection<Integer> ids, String sort, boolean desc, int limit, int offset) {
        var p = HS_TB_01170;
        Field<?> column = sort == null ? null : sortColumn(sort);
        SortField<?>[] order = column == null
                ? new SortField<?>[] {p.DS_NOME_HS_TB_01170.asc()}
                : new SortField<?>[] {(desc ? column.desc() : column.asc()).nullsLast(), p.DS_NOME_HS_TB_01170.asc()};
        return listQuery()
                .where(listWhere(f))
                .and(ids == null ? noCondition() : p.PK_ID_HS_TB_01170.in(ids))
                .orderBy(order)
                .limit(limit)
                .offset(offset)
                .fetch(PersonsDAO::listItem);
    }

    /** the list rows of these persons (any order) */
    public List<PersonListItemDTO> rowsOf(ListFilter f, Collection<Integer> ids) {
        return listQuery()
                .where(listWhere(f))
                .and(HS_TB_01170.PK_ID_HS_TB_01170.in(ids))
                .fetch(PersonsDAO::listItem);
    }

    private org.jooq.SelectOnConditionStep<Record> listQuery() {
        var p = HS_TB_01170;
        var f2 = HS_TB_01175;
        var e = HS_TB_01050;
        var d = HS_TB_01060;
        var c = HS_TB_01160;
        return tenant.dsl()
                .select(List.<org.jooq.SelectFieldOrAsterisk>of(
                        p.PK_ID_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        cpfPlain(f2.DS_CPF_NUMERO).as("cpf"),
                        e.DS_RZ_TB_01050,
                        d.DS_DES_TB_01060,
                        c.DS_DESC_01160,
                        p.DT_ADMS_HS_TB_01170,
                        coalesce(p.CK_DESL_01170, inline(false)).as("dismissed"),
                        FACES.ID,
                        field(FACES.IMG_BS_64.isNotNull().and(FACES.IMG_BS_64.ne(inline(""))))
                                .as("has_photo"),
                        field(FACES.FACE_DESCRIPTOR.isNotNull()).as("has_descriptor")))
                .from(p)
                .leftJoin(f2)
                .on(f2.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(FACES)
                .on(FACES.FK_ID_HS_TB_01170.eq(personKey(p.PK_ID_HS_TB_01170)))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(d)
                .on(d.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170));
    }

    private static PersonListItemDTO listItem(Record r) {
        var p = HS_TB_01170;
        LocalDateTime adm = r.get(p.DT_ADMS_HS_TB_01170);
        return new PersonListItemDTO(
                r.get(p.PK_ID_HS_TB_01170),
                r.get(p.NM_CODCH_HS_TB_01170),
                r.get(p.NM_CODF_HS_TB_01170),
                r.get(p.DS_NOME_HS_TB_01170),
                r.get("cpf", String.class),
                r.get(HS_TB_01050.DS_RZ_TB_01050),
                r.get(HS_TB_01060.DS_DES_TB_01060),
                r.get(HS_TB_01160.DS_DESC_01160),
                adm == null ? null : adm.toLocalDate(),
                Boolean.TRUE.equals(r.get("dismissed", Boolean.class)),
                r.get(FACES.ID),
                Boolean.TRUE.equals(r.get("has_photo", Boolean.class)),
                Boolean.TRUE.equals(r.get("has_descriptor", Boolean.class)));
    }

    /** a person (not filtered by status) by badge or CPF (last 11 digits), within the companies */
    public PersonSearchResultDTO findByBadgeOrCpf(Long badge, String cpfLast11, Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        var f2 = HS_TB_01175;
        Condition any = DSL.falseCondition();
        if (badge != null) any = any.or(p.NM_CODCH_HS_TB_01170.eq(badge));
        if (cpfLast11 != null)
            any = any.or(right(cpfPlain(f2.DS_CPF_NUMERO), 11).eq(cpfLast11));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        cpfPlain(f2.DS_CPF_NUMERO),
                        field(FACES.IMG_BS_64.isNotNull().and(FACES.IMG_BS_64.ne(inline("")))))
                .from(p)
                .leftJoin(f2)
                .on(f2.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(FACES)
                .on(FACES.FK_ID_HS_TB_01170.eq(personKey(p.PK_ID_HS_TB_01170)))
                .where(any)
                .and(PersonConditions.companyScope(p, companyIds))
                .limit(1)
                .fetchOne(r -> new PersonSearchResultDTO(
                        r.value1(), r.value2(), r.value3(), r.value4(), Boolean.TRUE.equals(r.value5())));
    }

    /** the active records of a CPF key, for the app (ordered by the id as text, as before) */
    public List<ActiveCpfRow> activeByCpf(String cpfKey) {
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        var e = HS_TB_01050;
        var c = HS_TB_01160;
        Field<String> cnpj = nullif(
                upper(DSL.regexpReplaceAll(
                        coalesce(e.DS_CNPJ_TB_01050, inline("")).collate(DSL.collation(DSL.quotedName("C"))),
                        "[^0-9A-Za-z]",
                        "")),
                inline(""));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODF_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        companyName(e),
                        c.DS_DESC_01160,
                        cnpj,
                        PersonConditions.cpfDigits(d.DS_CPF_NUMERO))
                .from(p)
                .join(d)
                .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.cpfKey(d.DS_CPF_NUMERO).eq(cpfKey))
                .orderBy(personKey(p.PK_ID_HS_TB_01170))
                .fetch(r -> new ActiveCpfRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        r.value8()));
    }

    /* ---------------- suggestions of a new person ---------------- */

    /** the code most used by the active persons in each linked registration (null when none) */
    public record UsualCodes(
            Object company,
            Object department,
            Object costCenter,
            Object jobTitle,
            Object schedule,
            Object parameter,
            Object calendar,
            Object lateTolerance,
            Object overtimeTolerance) {}

    public UsualCodes mostUsedCodes(Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return new UsualCodes(
                mostUsedCode(
                        p.FK_EMPR_HS_TB_01170,
                        HS_TB_01050,
                        HS_TB_01050.PK_ID_TB_01050,
                        HS_TB_01050.CD_COD_TB_01050,
                        companyIds),
                mostUsedCode(
                        p.FK_DPT_HS_TB_01170,
                        HS_TB_01060,
                        HS_TB_01060.PK_ID_TB_01060,
                        HS_TB_01060.CD_COD_TB_01060,
                        companyIds),
                mostUsedCode(
                        p.FK_CTRC_HS_TB_01170,
                        HS_TB_01150,
                        HS_TB_01150.PK_ID_01150,
                        HS_TB_01150.CD_COD_01150,
                        companyIds),
                mostUsedCode(
                        p.FK_CARG_HS_TB_01170,
                        HS_TB_01160,
                        HS_TB_01160.PK_ID_01160,
                        HS_TB_01160.CD_COD_01160,
                        companyIds),
                mostUsedCode(
                        p.FK_HOR_HS_TB_01140, HS_TB_01140, HS_TB_01140.PK_ID_01140, HS_TB_01140.CD_CODIGO, companyIds),
                mostUsedCode(
                        p.FK_PRD_HS_TB_01120,
                        HS_TB_01120,
                        HS_TB_01120.PK_ID_01120,
                        HS_TB_01120.CD_COD_01120,
                        companyIds),
                mostUsedCode(
                        p.FK_CALN_HS_TB_01130,
                        HS_TB_01130,
                        HS_TB_01130.PK_ID_01130,
                        HS_TB_01130.CD_COD_01130,
                        companyIds),
                mostUsedCode(
                        p.FK_TATR_HS_TB_01190,
                        HS_TB_01090,
                        HS_TB_01090.PK_ID_01090,
                        HS_TB_01090.CD_COD_01090,
                        companyIds),
                mostUsedCode(
                        p.FK_THEX_HS_TB_01180,
                        HS_TB_01080,
                        HS_TB_01080.PK_ID_01080,
                        HS_TB_01080.CD_COD_01080,
                        companyIds));
    }

    /** the code most used by the active persons in a linked registration (ties: the lowest code); null when none */
    private Object mostUsedCode(
            Field<Integer> personFk,
            Table<Record> table,
            Field<Integer> tablePk,
            Field<?> code,
            Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(code)
                .from(p)
                .join(table)
                .on(tablePk.eq(personFk))
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(code)
                .orderBy(DSL.count().desc(), code.asc())
                .limit(1)
                .fetchOne(0);
    }

    /** every badge in use (deleted and dismissed included) */
    public Set<Long> badgesInUse() {
        return new HashSet<>(tenant.dsl()
                .select(HS_TB_01170.NM_CODCH_HS_TB_01170)
                .from(HS_TB_01170)
                .fetch(HS_TB_01170.NM_CODCH_HS_TB_01170));
    }

    /** the highest badge up to 10x the median badge (outliers out); 0 when none */
    public long highestUsualBadge() {
        var p = HS_TB_01170;
        var median = field(select(percentileCont(BigDecimal.valueOf(0.5)).withinGroupOrderBy(p.NM_CODCH_HS_TB_01170))
                .from(p));
        Long v = tenant.dsl()
                .select(max(p.NM_CODCH_HS_TB_01170))
                .from(p)
                .where(p.NM_CODCH_HS_TB_01170.cast(SQLDataType.NUMERIC).le(median.mul(inline(10))))
                .fetchOne(0, Long.class);
        return v == null ? 0 : v;
    }

    /** the most used monthly base (minutes) of the persons not deleted; null when none */
    public Integer mostUsedMonthlyBase(Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.CD_BASE_HORASMES)
                .from(p)
                .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(p.CD_BASE_HORASMES.gt(0))
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(p.CD_BASE_HORASMES)
                .orderBy(DSL.count().desc())
                .limit(1)
                .fetchOne(p.CD_BASE_HORASMES);
    }

    /** the most used mobile area code of the persons not deleted; null when none */
    public String mostUsedAreaCode(Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        return tenant.dsl()
                .select(nullif(d.DS_DDD_CELELULAR, inline("")))
                .from(d)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(d.FK_ID_TB_01170))
                .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(coalesce(d.DS_DDD_CELELULAR, inline("")).ne(inline("")))
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(nullif(d.DS_DDD_CELELULAR, inline("")))
                .orderBy(DSL.count().desc())
                .limit(1)
                .fetchOne(0, String.class);
    }
}
