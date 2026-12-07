package com.projecterp.ponto.dao.documents;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.DOC_ASSINATURAS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.DOC_DOCUMENTOS_API;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.countDistinct;
import static org.jooq.impl.DSL.currentLocalDate;
import static org.jooq.impl.DSL.currentLocalDateTime;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.falseCondition;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.localDateTimeSub;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.min;
import static org.jooq.impl.DSL.position;
import static org.jooq.impl.DSL.round;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;
import static org.jooq.impl.DSL.toChar;
import static org.jooq.impl.DSL.translate;
import static org.jooq.impl.DSL.upper;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.dtos.documents.AppDocumentItemDTO;
import com.projecterp.ponto.dtos.documents.DocumentDTO;
import com.projecterp.ponto.dtos.documents.DocumentPersonDTO;
import com.projecterp.ponto.dtos.documents.DocumentSignatureDTO;
import com.projecterp.ponto.dtos.documents.DocumentSummaryDTO;
import com.projecterp.ponto.dtos.documents.DocumentsPanelDTO;
import com.projecterp.ponto.dtos.documents.SignatureSearchItemDTO;
import com.projecterp.ponto.enums.DocumentValues.HtmlPosition;
import com.projecterp.ponto.enums.DocumentValues.Source;
import com.projecterp.ponto.enums.DocumentValues.Status;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DatePart;
import org.jooq.Field;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

/*
 * Documents for the employees to sign (doc_documentos_api) and each employee's copy (doc_assinaturas_api) in the
 * session's tenant: publish, lists, dashboard, search, the app and the signature. jOOQ only; the transaction is the
 * service's. The stored values (status, source, html position) are mapped to the contract with enums/DocumentValues.
 */
@Repository
@RequiredArgsConstructor
public class DocumentsDAO {
    private static final String SIGNED = Status.SIGNED.stored();

    /** letters with accents and their plain form (the search ignores accents, as before) */
    private static final String ACCENTED = "ÁÀÂÃÄÉÈÊËÍÌÎÏÓÒÔÕÖÚÙÛÜÇ";

    private static final String PLAIN = "AAAAAEEEEIIIIOOOOOUUUUC";

    private final TenantDsl tenant;

    /** a new document (stored values) */
    public record NewDocument(
            String title,
            String description,
            String type,
            String source,
            byte[] file,
            String fileName,
            String html,
            Integer page,
            Float x,
            Float y,
            Float w,
            Float h,
            String htmlPosition,
            LocalDate periodStart,
            LocalDate periodEnd,
            Integer companyId,
            String createdBy,
            String hash) {}

    /** an employee's copy with its document, the employee and the company (signed file, app, ZIP) */
    public record SignatureRow(
            int id,
            int personId,
            String copyHtml,
            String status,
            LocalDateTime seenAt,
            LocalDateTime signedAt,
            byte[] signature,
            byte[] photo,
            Float similarity,
            String device,
            String ip,
            String geo,
            String hash,
            String title,
            String type,
            byte[] file,
            String documentHtml,
            Integer page,
            Float x,
            Float y,
            Float w,
            Float h,
            String htmlPosition,
            String documentHash,
            LocalDate periodStart,
            LocalDate periodEnd,
            String name,
            Long badge,
            Integer companyId,
            String companyName,
            String cpf) {

        public boolean signed() {
            return SIGNED.equals(status);
        }
    }

    /** how many employees received the document and how many of them are in the caller's companies */
    public record Scope(int total, int mine) {}

    /** the original file of a document */
    public record Original(String type, byte[] file, String html) {}

    /** a company/department/job title row of the filter options */
    public record FilterRow(
            Integer companyId,
            String company,
            Integer departmentId,
            String department,
            Integer jobTitleId,
            String jobTitle) {}

    /** the search filters already checked (stored values; null = no filter) */
    public record SearchFilter(
            String personDigits,
            String personName,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            String documentTitle,
            Boolean signed,
            String source,
            LocalDate from,
            LocalDate to) {

        public static final SearchFilter NONE =
                new SearchFilter(null, null, null, null, null, null, null, null, null, null);
    }

    /** the signature written by the app */
    public record SignatureWrite(
            int signatureId,
            byte[] signature,
            byte[] photo,
            float similarity,
            String device,
            String ip,
            String geo,
            String hash) {}

    /* ---------------------------------------------------------------- publish */
    public int insertDocument(NewDocument d) {
        var t = DOC_DOCUMENTOS_API;
        return tenant.dsl()
                .insertInto(t)
                .set(t.DS_TITULO, d.title())
                .set(t.DS_DESCRICAO, d.description())
                .set(t.DS_TIPO, d.type())
                .set(t.DS_ORIGEM, d.source())
                .set(t.BL_ARQUIVO, d.file())
                .set(t.DS_NOME_ARQUIVO, d.fileName())
                .set(t.DS_HTML, d.html())
                .set(t.NM_PAGINA, d.page())
                .set(t.NM_X, d.x())
                .set(t.NM_Y, d.y())
                .set(t.NM_W, d.w())
                .set(t.NM_H, d.h())
                .set(t.DS_POS_HTML, d.htmlPosition())
                .set(t.DT_PERIODO_INI, d.periodStart())
                .set(t.DT_PERIODO_FIM, d.periodEnd())
                .set(t.FK_EMPRESA, d.companyId())
                .set(t.DS_CRIADO_POR, d.createdBy())
                .set(t.DS_HASH, d.hash())
                .returningResult(t.PK_ID)
                .fetchOne(t.PK_ID);
    }

    /** one copy per employee (a repeated employee is ignored); html = the copy's own content (time card) */
    public void insertSignature(int documentId, int personId, String html) {
        var a = DOC_ASSINATURAS_API;
        tenant.dsl()
                .insertInto(a)
                .set(a.FK_DOC, documentId)
                .set(a.FK_PESSOA, personId)
                .set(a.DS_HTML, html)
                .onConflictDoNothing()
                .execute();
    }

    /** the persons among the ids that are in the companies */
    public Set<Integer> personsInCompanies(Collection<Integer> personIds, Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return new HashSet<>(tenant.dsl()
                .select(p.PK_ID_HS_TB_01170)
                .from(p)
                .where(p.PK_ID_HS_TB_01170.in(personIds))
                .and(p.FK_EMPR_HS_TB_01170.in(companyIds))
                .fetch(p.PK_ID_HS_TB_01170));
    }

    /** the persons among the ids that exist */
    public Set<Integer> existingPersons(Collection<Integer> personIds) {
        var p = HS_TB_01170;
        return new HashSet<>(tenant.dsl()
                .select(p.PK_ID_HS_TB_01170)
                .from(p)
                .where(p.PK_ID_HS_TB_01170.in(personIds))
                .fetch(p.PK_ID_HS_TB_01170));
    }

    public Scope scope(int documentId, Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(count(), count().filterWhere(p.FK_EMPR_HS_TB_01170.in(companyIds)))
                .from(a)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(a.FK_PESSOA))
                .where(a.FK_DOC.eq(documentId))
                .fetchOne(r -> new Scope(r.value1(), r.value2()));
    }

    /* ---------------------------------------------------------------- one copy */
    public SignatureRow signature(int signatureId) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        var f = HS_TB_01175;
        Field<String> companyName =
                field(select(e.DS_RZ_TB_01050).from(e).where(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170)));
        Field<String> cpf = field(select(f.DS_CPF_NUMERO)
                .from(f)
                .where(f.FK_ID_TB_01170.eq(a.FK_PESSOA))
                .limit(1));
        return tenant.dsl()
                .select(
                        a.PK_ID,
                        a.FK_PESSOA,
                        a.DS_HTML,
                        a.DS_STATUS,
                        a.DT_VISTO,
                        a.DT_ASSINADO,
                        a.BL_ASSINATURA,
                        a.BL_FOTO,
                        a.NM_SIMILARIDADE,
                        a.DS_DISPOSITIVO,
                        a.DS_IP,
                        a.DS_GEO,
                        a.DS_HASH,
                        d.DS_TITULO,
                        d.DS_TIPO,
                        d.BL_ARQUIVO,
                        d.DS_HTML,
                        d.NM_PAGINA,
                        d.NM_X,
                        d.NM_Y,
                        d.NM_W,
                        d.NM_H)
                .select(
                        d.DS_POS_HTML,
                        d.DS_HASH,
                        d.DT_PERIODO_INI,
                        d.DT_PERIODO_FIM,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        companyName,
                        cpf)
                .from(a)
                .join(d)
                .on(d.PK_ID.eq(a.FK_DOC))
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(a.FK_PESSOA))
                .where(a.PK_ID.eq(signatureId))
                .and(d.CK_ATIVO.isTrue())
                .fetchOne(r -> new SignatureRow(
                        r.get(a.PK_ID),
                        r.get(a.FK_PESSOA),
                        r.get(a.DS_HTML),
                        r.get(a.DS_STATUS),
                        r.get(a.DT_VISTO),
                        r.get(a.DT_ASSINADO),
                        r.get(a.BL_ASSINATURA),
                        r.get(a.BL_FOTO),
                        r.get(a.NM_SIMILARIDADE),
                        r.get(a.DS_DISPOSITIVO),
                        r.get(a.DS_IP),
                        r.get(a.DS_GEO),
                        r.get(a.DS_HASH),
                        r.get(d.DS_TITULO),
                        r.get(d.DS_TIPO),
                        r.get(d.BL_ARQUIVO),
                        r.get(d.DS_HTML),
                        r.get(d.NM_PAGINA),
                        r.get(d.NM_X),
                        r.get(d.NM_Y),
                        r.get(d.NM_W),
                        r.get(d.NM_H),
                        r.get(d.DS_POS_HTML),
                        r.get(d.DS_HASH),
                        r.get(d.DT_PERIODO_INI),
                        r.get(d.DT_PERIODO_FIM),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(p.NM_CODCH_HS_TB_01170),
                        r.get(p.FK_EMPR_HS_TB_01170),
                        r.get(companyName),
                        r.get(cpf)));
    }

    /** the face descriptors (JSON) of the employee and of the double links with the same CPF */
    public List<String> faceDescriptors(int personId) {
        var p = HS_TB_01170;
        var d = HS_TB_01175;
        String cpfKey = tenant.dsl()
                .select(PersonConditions.cpfKey(d.DS_CPF_NUMERO))
                .from(d)
                .where(d.FK_ID_TB_01170.eq(personId))
                .limit(1)
                .fetchOne(0, String.class);
        Condition sameCpf = cpfKey == null || cpfKey.length() != 11
                ? falseCondition()
                : coalesce(p.CK_DPLV_HS_TB_01170, inline(false))
                        .isTrue()
                        .and(PersonConditions.cpfKey(d.DS_CPF_NUMERO).eq(cpfKey));
        return tenant.dsl()
                .select(FACES.FACE_DESCRIPTOR)
                .from(FACES)
                .where(FACES.FACE_DESCRIPTOR.isNotNull())
                .and(FACES.FK_ID_HS_TB_01170.in(select(PersonConditions.personKey(p.PK_ID_HS_TB_01170))
                        .from(p)
                        .leftJoin(d)
                        .on(d.FK_ID_TB_01170.eq(p.PK_ID_HS_TB_01170))
                        .where(p.PK_ID_HS_TB_01170.eq(personId).or(sameCpf))))
                .fetch(FACES.FACE_DESCRIPTOR);
    }

    /* ---------------------------------------------------------------- panel lists */
    public List<DocumentPersonDTO> activePersons(Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        var e = HS_TB_01050;
        var dp = HS_TB_01060;
        var c = HS_TB_01160;
        Field<Boolean> hasFace = field(exists(selectOne()
                .from(FACES)
                .where(FACES.FK_ID_HS_TB_01170.eq(PersonConditions.personKey(p.PK_ID_HS_TB_01170)))
                .and(FACES.FACE_DESCRIPTOR.isNotNull())));
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        e.DS_RZ_TB_01050,
                        dp.DS_DES_TB_01060,
                        c.DS_DESC_01160,
                        hasFace)
                .from(p)
                .leftJoin(e)
                .on(e.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(dp)
                .on(dp.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .leftJoin(c)
                .on(c.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170))
                .where(PersonConditions.activePerson(p))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new DocumentPersonDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        r.value7(),
                        Boolean.TRUE.equals(r.value8())));
    }

    /** the last 500 active documents with a copy for the caller's companies */
    public List<DocumentSummaryDTO> documents(Collection<Integer> companyIds) {
        var d = DOC_DOCUMENTOS_API;
        var a = DOC_ASSINATURAS_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        d.PK_ID,
                        d.DS_TITULO,
                        d.DS_DESCRICAO,
                        d.DS_TIPO,
                        d.DS_ORIGEM,
                        d.DT_PERIODO_INI,
                        d.DT_PERIODO_FIM,
                        d.DT_CRIADO,
                        d.DS_CRIADO_POR,
                        count(a.PK_ID),
                        count(a.PK_ID).filterWhere(a.DS_STATUS.eq(SIGNED)),
                        count(a.PK_ID).filterWhere(a.DT_VISTO.isNotNull().and(a.DS_STATUS.ne(SIGNED))))
                .from(d)
                .join(a)
                .on(a.FK_DOC.eq(d.PK_ID))
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(a.FK_PESSOA))
                .where(d.CK_ATIVO.isTrue())
                .and(PersonConditions.companyScope(p, companyIds))
                .groupBy(d.PK_ID)
                .orderBy(d.DT_CRIADO.desc())
                .limit(500)
                .fetch(r -> new DocumentSummaryDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        Source.apiOf(r.value5()),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10(),
                        r.value11(),
                        r.value12()));
    }

    /* ---------------------------------------------------------------- dashboard */
    private Condition panelBase(Collection<Integer> companyIds) {
        return DOC_DOCUMENTOS_API.CK_ATIVO.isTrue().and(PersonConditions.companyScope(HS_TB_01170, companyIds));
    }

    private org.jooq.SelectJoinStep<?> panelFrom(org.jooq.SelectSelectStep<?> select) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        return select.from(a).join(d).on(d.PK_ID.eq(a.FK_DOC)).join(p).on(p.PK_ID_HS_TB_01170.eq(a.FK_PESSOA));
    }

    public DocumentsPanelDTO.Totals panelTotals(Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        Condition signed = a.DS_STATUS.eq(SIGNED);
        Condition pending = a.DS_STATUS.ne(SIGNED);
        var q = tenant.dsl()
                .select(
                        countDistinct(d.PK_ID),
                        count(),
                        count().filterWhere(signed),
                        count().filterWhere(pending),
                        count().filterWhere(pending.and(a.DT_VISTO.isNotNull())),
                        count().filterWhere(signed.and(
                                a.DT_ASSINADO.ge(localDateTimeSub(currentLocalDateTime(), inline(7), DatePart.DAY)))),
                        countDistinct(a.FK_PESSOA).filterWhere(pending),
                        round(org.jooq.impl.DSL.avg(a.NM_SIMILARIDADE).filterWhere(signed))
                                .cast(SQLDataType.INTEGER));
        return panelFrom(q)
                .where(panelBase(companyIds))
                .fetchOne(r -> new DocumentsPanelDTO.Totals(
                        r.get(0, Integer.class),
                        r.get(1, Integer.class),
                        r.get(2, Integer.class),
                        r.get(3, Integer.class),
                        r.get(4, Integer.class),
                        r.get(5, Integer.class),
                        r.get(6, Integer.class),
                        r.get(7, Integer.class)));
    }

    public List<DocumentsPanelDTO.Period> panelByPeriod(Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        return panelFrom(tenant.dsl()
                        .select(
                                d.DT_PERIODO_INI,
                                d.DT_PERIODO_FIM,
                                count(),
                                count().filterWhere(a.DS_STATUS.eq(SIGNED))))
                .where(panelBase(companyIds))
                .and(d.DT_PERIODO_INI.isNotNull())
                .groupBy(d.DT_PERIODO_INI, d.DT_PERIODO_FIM)
                .orderBy(d.DT_PERIODO_INI.desc())
                .limit(12)
                .fetch(r -> new DocumentsPanelDTO.Period(
                        r.get(d.DT_PERIODO_INI),
                        r.get(d.DT_PERIODO_FIM),
                        r.get(2, Integer.class),
                        r.get(3, Integer.class)));
    }

    public List<DocumentsPanelDTO.Document> panelByDocument(Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        return panelFrom(
                        tenant.dsl().select(d.PK_ID, d.DS_TITULO, count(), count().filterWhere(a.DS_STATUS.eq(SIGNED))))
                .where(panelBase(companyIds))
                .groupBy(d.PK_ID, d.DS_TITULO)
                .orderBy(max(d.DT_CRIADO).desc())
                .limit(8)
                .fetch(r -> new DocumentsPanelDTO.Document(
                        r.get(d.PK_ID), r.get(d.DS_TITULO), r.get(2, Integer.class), r.get(3, Integer.class)));
    }

    public List<DocumentsPanelDTO.PendingPerson> panelPending(Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        Field<Integer> pending = count();
        Field<LocalDateTime> oldest = min(d.DT_CRIADO);
        return panelFrom(tenant.dsl()
                        .select(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170, pending, oldest))
                .where(panelBase(companyIds))
                .and(a.DS_STATUS.ne(SIGNED))
                .groupBy(p.PK_ID_HS_TB_01170, p.DS_NOME_HS_TB_01170, p.NM_CODCH_HS_TB_01170)
                .orderBy(pending.desc(), oldest.asc())
                .limit(10)
                .fetch(r -> new DocumentsPanelDTO.PendingPerson(
                        r.get(p.PK_ID_HS_TB_01170),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(p.NM_CODCH_HS_TB_01170),
                        r.get(pending),
                        r.get(oldest)));
    }

    public List<DocumentsPanelDTO.Recent> panelRecent(Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        return panelFrom(tenant.dsl()
                        .select(
                                a.PK_ID,
                                a.FK_DOC,
                                d.DS_TITULO,
                                p.DS_NOME_HS_TB_01170,
                                a.DT_ASSINADO,
                                a.NM_SIMILARIDADE))
                .where(panelBase(companyIds))
                .and(a.DS_STATUS.eq(SIGNED))
                .orderBy(a.DT_ASSINADO.desc())
                .limit(8)
                .fetch(r -> new DocumentsPanelDTO.Recent(
                        r.get(a.PK_ID),
                        r.get(a.FK_DOC),
                        r.get(d.DS_TITULO),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(a.DT_ASSINADO),
                        r.get(a.NM_SIMILARIDADE)));
    }

    /** signatures per day of the last 14 days (day "yyyy-mm-dd") */
    public List<DocumentsPanelDTO.Day> panelDays(Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        Field<String> day = toChar(a.DT_ASSINADO.cast(SQLDataType.LOCALDATE), inline("YYYY-MM-DD"));
        return panelFrom(tenant.dsl().select(day, count()))
                .where(panelBase(companyIds))
                .and(a.DS_STATUS.eq(SIGNED))
                .and(a.DT_ASSINADO
                        .cast(SQLDataType.LOCALDATE)
                        .ge(currentLocalDate().minus(13)))
                .groupBy(day)
                .orderBy(day)
                .fetch(r -> new DocumentsPanelDTO.Day(r.get(day), r.get(1, Integer.class)));
    }

    /* ---------------------------------------------------------------- one document */
    public DocumentDTO document(int id) {
        var d = DOC_DOCUMENTOS_API;
        return tenant.dsl()
                .select(
                        d.PK_ID,
                        d.DS_TITULO,
                        d.DS_DESCRICAO,
                        d.DS_TIPO,
                        d.DS_ORIGEM,
                        d.DS_NOME_ARQUIVO,
                        d.NM_PAGINA,
                        d.NM_X,
                        d.NM_Y,
                        d.NM_W,
                        d.NM_H,
                        d.DS_POS_HTML,
                        d.DT_PERIODO_INI,
                        d.DT_PERIODO_FIM,
                        d.DT_CRIADO,
                        d.DS_CRIADO_POR)
                .from(d)
                .where(d.PK_ID.eq(id))
                .and(d.CK_ATIVO.isTrue())
                .fetchOne(r -> new DocumentDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        Source.apiOf(r.value5()),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10(),
                        r.value11(),
                        HtmlPosition.apiOf(r.value12()),
                        r.value13(),
                        r.value14(),
                        r.value15(),
                        r.value16()));
    }

    /** the copies of a document in the caller's companies: pending first, then by name */
    public List<DocumentSignatureDTO> documentSignatures(int documentId, Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        a.PK_ID,
                        a.FK_PESSOA,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        a.DS_STATUS,
                        a.DT_VISTO,
                        a.DT_ASSINADO,
                        a.NM_SIMILARIDADE,
                        a.DS_DISPOSITIVO,
                        a.DS_GEO,
                        a.BL_FOTO.isNotNull())
                .from(a)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(a.FK_PESSOA))
                .where(a.FK_DOC.eq(documentId))
                .and(PersonConditions.companyScope(p, companyIds))
                .orderBy(when(a.DS_STATUS.eq(SIGNED), inline(1)).otherwise(inline(0)), p.DS_NOME_HS_TB_01170)
                .fetch(r -> new DocumentSignatureDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        Status.apiOf(r.value5()),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        r.value9(),
                        r.value10(),
                        Boolean.TRUE.equals(r.value11())));
    }

    public void archive(int id) {
        tenant.dsl()
                .update(DOC_DOCUMENTOS_API)
                .set(DOC_DOCUMENTOS_API.CK_ATIVO, false)
                .where(DOC_DOCUMENTOS_API.PK_ID.eq(id))
                .execute();
    }

    /** locks the document for the delete; false when it does not exist */
    public boolean lockDocument(int id) {
        return tenant.dsl()
                        .select(DOC_DOCUMENTOS_API.PK_ID)
                        .from(DOC_DOCUMENTOS_API)
                        .where(DOC_DOCUMENTOS_API.PK_ID.eq(id))
                        .forUpdate()
                        .fetchOne()
                != null;
    }

    public int signedCount(int documentId) {
        return tenant.dsl()
                .fetchCount(
                        DOC_ASSINATURAS_API,
                        DOC_ASSINATURAS_API.FK_DOC.eq(documentId).and(DOC_ASSINATURAS_API.DS_STATUS.eq(SIGNED)));
    }

    /** deletes the document and its copies */
    public void deleteDocument(int id) {
        tenant.dsl()
                .deleteFrom(DOC_ASSINATURAS_API)
                .where(DOC_ASSINATURAS_API.FK_DOC.eq(id))
                .execute();
        tenant.dsl()
                .deleteFrom(DOC_DOCUMENTOS_API)
                .where(DOC_DOCUMENTOS_API.PK_ID.eq(id))
                .execute();
    }

    public Original original(int id) {
        var d = DOC_DOCUMENTOS_API;
        return tenant.dsl()
                .select(d.DS_TIPO, d.BL_ARQUIVO, d.DS_HTML)
                .from(d)
                .where(d.PK_ID.eq(id))
                .and(d.CK_ATIVO.isTrue())
                .fetchOne(r -> new Original(r.value1(), r.value2(), r.value3()));
    }

    /* ---------------------------------------------------------------- search */
    private static Field<String> unaccented(Field<String> column) {
        return translate(
                upper(column.collate(org.jooq.impl.DSL.collation(org.jooq.impl.DSL.quotedName("C")))),
                inline(ACCENTED),
                inline(PLAIN));
    }

    private static Condition searchCondition(SearchFilter f, Collection<Integer> companyIds) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        Condition c = d.CK_ATIVO.isTrue().and(PersonConditions.companyScope(p, companyIds));
        if (f.personDigits() != null)
            c = c.and(p.NM_CODCH_HS_TB_01170
                    .cast(String.class)
                    .eq(f.personDigits())
                    .or(p.NM_CODF_HS_TB_01170.eq(f.personDigits())));
        if (f.personName() != null)
            c = c.and(
                    position(unaccented(p.DS_NOME_HS_TB_01170), f.personName()).gt(0));
        if (f.companyId() != null) c = c.and(p.FK_EMPR_HS_TB_01170.eq(f.companyId()));
        if (f.departmentId() != null) c = c.and(p.FK_DPT_HS_TB_01170.eq(f.departmentId()));
        if (f.jobTitleId() != null) c = c.and(p.FK_CARG_HS_TB_01170.eq(f.jobTitleId()));
        if (f.documentTitle() != null)
            c = c.and(position(unaccented(d.DS_TITULO), f.documentTitle()).gt(0));
        if (f.signed() != null) c = c.and(f.signed() ? a.DS_STATUS.eq(SIGNED) : a.DS_STATUS.ne(SIGNED));
        if (f.source() != null) c = c.and(d.DS_ORIGEM.eq(f.source()));
        if (f.from() != null)
            c = c.and(coalesce(d.DT_PERIODO_FIM, d.DT_CRIADO.cast(SQLDataType.LOCALDATE))
                    .ge(f.from()));
        if (f.to() != null)
            c = c.and(coalesce(d.DT_PERIODO_INI, d.DT_CRIADO.cast(SQLDataType.LOCALDATE))
                    .le(f.to()));
        return c;
    }

    private org.jooq.SelectOnConditionStep<?> searchFrom(org.jooq.SelectSelectStep<?> select) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        return select.from(a)
                .join(d)
                .on(d.PK_ID.eq(a.FK_DOC))
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(a.FK_PESSOA))
                .leftJoin(HS_TB_01050)
                .on(HS_TB_01050.PK_ID_TB_01050.eq(p.FK_EMPR_HS_TB_01170))
                .leftJoin(HS_TB_01060)
                .on(HS_TB_01060.PK_ID_TB_01060.eq(p.FK_DPT_HS_TB_01170))
                .leftJoin(HS_TB_01160)
                .on(HS_TB_01160.PK_ID_01160.eq(p.FK_CARG_HS_TB_01170));
    }

    public List<FilterRow> filterOptions(Collection<Integer> companyIds) {
        return searchFrom(tenant.dsl()
                        .selectDistinct(
                                HS_TB_01050.PK_ID_TB_01050,
                                HS_TB_01050.DS_RZ_TB_01050,
                                HS_TB_01060.PK_ID_TB_01060,
                                HS_TB_01060.DS_DES_TB_01060,
                                HS_TB_01160.PK_ID_01160,
                                HS_TB_01160.DS_DESC_01160))
                .where(searchCondition(SearchFilter.NONE, companyIds))
                .fetch(r -> new FilterRow(
                        r.get(HS_TB_01050.PK_ID_TB_01050),
                        r.get(HS_TB_01050.DS_RZ_TB_01050),
                        r.get(HS_TB_01060.PK_ID_TB_01060),
                        r.get(HS_TB_01060.DS_DES_TB_01060),
                        r.get(HS_TB_01160.PK_ID_01160),
                        r.get(HS_TB_01160.DS_DESC_01160)));
    }

    /** up to `limit` copies by company, name and newest document */
    public List<SignatureSearchItemDTO> search(SearchFilter f, Collection<Integer> companyIds, int limit) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        var p = HS_TB_01170;
        return searchFrom(tenant.dsl()
                        .select(
                                a.PK_ID,
                                d.PK_ID,
                                d.DS_TITULO,
                                d.DS_TIPO,
                                d.DS_ORIGEM,
                                d.DT_PERIODO_INI,
                                d.DT_PERIODO_FIM,
                                d.DT_CRIADO,
                                p.PK_ID_HS_TB_01170,
                                p.DS_NOME_HS_TB_01170,
                                p.NM_CODCH_HS_TB_01170,
                                HS_TB_01050.DS_RZ_TB_01050,
                                HS_TB_01060.DS_DES_TB_01060,
                                HS_TB_01160.DS_DESC_01160,
                                a.DS_STATUS,
                                a.DT_VISTO,
                                a.DT_ASSINADO,
                                a.NM_SIMILARIDADE))
                .where(searchCondition(f, companyIds))
                .orderBy(HS_TB_01050.DS_RZ_TB_01050, p.DS_NOME_HS_TB_01170, d.DT_CRIADO.desc())
                .limit(limit)
                .fetch(r -> new SignatureSearchItemDTO(
                        r.get(a.PK_ID),
                        r.get(d.PK_ID),
                        r.get(d.DS_TITULO),
                        r.get(d.DS_TIPO),
                        Source.apiOf(r.get(d.DS_ORIGEM)),
                        r.get(d.DT_PERIODO_INI),
                        r.get(d.DT_PERIODO_FIM),
                        r.get(d.DT_CRIADO),
                        r.get(p.PK_ID_HS_TB_01170),
                        r.get(p.DS_NOME_HS_TB_01170),
                        r.get(p.NM_CODCH_HS_TB_01170),
                        r.get(HS_TB_01050.DS_RZ_TB_01050),
                        r.get(HS_TB_01060.DS_DES_TB_01060),
                        r.get(HS_TB_01160.DS_DESC_01160),
                        Status.apiOf(r.get(a.DS_STATUS)),
                        r.get(a.DT_VISTO),
                        r.get(a.DT_ASSINADO),
                        r.get(a.NM_SIMILARIDADE)));
    }

    /** the ids of up to `limit` copies the filter finds */
    public List<Integer> searchIds(SearchFilter f, Collection<Integer> companyIds, int limit) {
        var a = DOC_ASSINATURAS_API;
        return searchFrom(tenant.dsl().select(a.PK_ID))
                .where(searchCondition(f, companyIds))
                .orderBy(a.PK_ID)
                .limit(limit)
                .fetch(a.PK_ID);
    }

    /* ---------------------------------------------------------------- app */
    /** the employee's active documents (up to 200): pending first, newest first */
    public List<AppDocumentItemDTO> personDocuments(int personId) {
        var a = DOC_ASSINATURAS_API;
        var d = DOC_DOCUMENTOS_API;
        return tenant.dsl()
                .select(
                        a.PK_ID,
                        d.DS_TITULO,
                        d.DS_DESCRICAO,
                        d.DS_TIPO,
                        d.DS_ORIGEM,
                        d.DT_PERIODO_INI,
                        d.DT_PERIODO_FIM,
                        d.DT_CRIADO,
                        a.DS_STATUS,
                        a.DT_ASSINADO)
                .from(a)
                .join(d)
                .on(d.PK_ID.eq(a.FK_DOC).and(d.CK_ATIVO.isTrue()))
                .where(a.FK_PESSOA.eq(personId))
                .orderBy(when(a.DS_STATUS.eq(SIGNED), inline(1)).otherwise(inline(0)), d.DT_CRIADO.desc())
                .limit(200)
                .fetch(r -> new AppDocumentItemDTO(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        Source.apiOf(r.value5()),
                        r.value6(),
                        r.value7(),
                        r.value8(),
                        Status.apiOf(r.value9()),
                        r.value10()));
    }

    public void markSeen(int signatureId) {
        tenant.dsl()
                .update(DOC_ASSINATURAS_API)
                .set(DOC_ASSINATURAS_API.DT_VISTO, currentLocalDateTime())
                .where(DOC_ASSINATURAS_API.PK_ID.eq(signatureId))
                .execute();
    }

    /** writes the signature; the rows changed (0 = it was already signed) */
    public int sign(SignatureWrite s) {
        var a = DOC_ASSINATURAS_API;
        return tenant.dsl()
                .update(a)
                .set(a.DS_STATUS, SIGNED)
                .set(a.DT_ASSINADO, currentLocalDateTime())
                .set(a.BL_ASSINATURA, s.signature())
                .set(a.BL_FOTO, s.photo())
                .set(a.NM_SIMILARIDADE, s.similarity())
                .set(a.DS_DISPOSITIVO, s.device())
                .set(a.DS_IP, s.ip())
                .set(a.DS_GEO, s.geo())
                .set(a.DS_HASH, s.hash())
                .set(a.DT_VISTO, coalesce(a.DT_VISTO, currentLocalDateTime()))
                .where(a.PK_ID.eq(s.signatureId()))
                .and(a.DS_STATUS.ne(SIGNED))
                .execute();
    }
}
