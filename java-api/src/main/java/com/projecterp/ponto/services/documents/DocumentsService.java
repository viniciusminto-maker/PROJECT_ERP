package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.dao.documents.DocumentsDAO;
import com.projecterp.ponto.dao.documents.DocumentsDAO.SignatureRow;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.documents.ConvertRequestDTO;
import com.projecterp.ponto.dtos.documents.ConvertResultDTO;
import com.projecterp.ponto.dtos.documents.DocumentDTO;
import com.projecterp.ponto.dtos.documents.DocumentDetailDTO;
import com.projecterp.ponto.dtos.documents.DocumentFileDTO;
import com.projecterp.ponto.dtos.documents.DocumentFiltersDTO;
import com.projecterp.ponto.dtos.documents.DocumentPersonDTO;
import com.projecterp.ponto.dtos.documents.DocumentSearchFilterDTO;
import com.projecterp.ponto.dtos.documents.DocumentSearchResultDTO;
import com.projecterp.ponto.dtos.documents.DocumentSummaryDTO;
import com.projecterp.ponto.dtos.documents.DocumentsPanelDTO;
import com.projecterp.ponto.dtos.documents.FilterOptionDTO;
import com.projecterp.ponto.dtos.documents.PositionDTO;
import com.projecterp.ponto.dtos.documents.PublishRequestDTO;
import com.projecterp.ponto.dtos.documents.PublishResultDTO;
import com.projecterp.ponto.dtos.documents.SignatureSearchItemDTO;
import com.projecterp.ponto.enums.DocumentValues;
import com.projecterp.ponto.enums.DocumentValues.HtmlPosition;
import com.projecterp.ponto.enums.DocumentValues.Source;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.HashUtils;
import java.nio.charset.StandardCharsets;
import java.text.Collator;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Documents for the employees to sign (panel side): convert and publish, the lists, the dashboard, a document with its
 * copies, archive, delete for good (only when nobody signed), the original, the photo/signature/signed file of a copy,
 * the search and its filters. Company scope: a restricted user only sees documents with a copy for his companies and
 * only the copies of his companies. The ZIP of many copies is in DocumentBatchService.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentsService {
    static final String NOT_FOUND = "Documento não encontrado.";

    /** the search shows at most this many copies */
    static final int SEARCH_LIMIT = 3000;

    private static final int TITLE_MAX = 200;
    private static final int CREATED_BY_MAX = 80;
    private static final Pattern DIGITS = Pattern.compile("^\\d+$");

    private final DocumentsDAO documents;
    private final DocumentConversionService conversion;
    private final DocumentRenderService render;
    private final CompanyScopeService scope;

    /** what a new document is made of (stored values) */
    public record DocumentInput(
            String title,
            String description,
            String source,
            DocumentConversionService.Converted file,
            String fileName,
            PositionDTO position,
            LocalDate periodStart,
            LocalDate periodEnd,
            Integer companyId) {}

    /** a stored document and how many copies it got */
    public record CreatedDocument(int id, int recipientCount) {}

    /* ---------------------------------------------------------------- convert and publish */
    public ConvertResultDTO convert(ConvertRequestDTO in) {
        DocumentConversionService.Converted c = conversion.convert(in);
        return new ConvertResultDTO(c.type(), c.html(), c.pdf() == null ? null : EncryptUtils.encodeBase64(c.pdf()));
    }

    /** publishes for the chosen employees (a restricted user: only the ones of his companies) */
    @Transactional
    public PublishResultDTO publish(PublishRequestDTO in, CredentialsDTO who) {
        scope.checkCompany(who, in.companyId());
        scope.checkPersons(who, in.personIds() == null ? List.of() : in.personIds());
        List<Integer> persons = validPersons(in.personIds());
        if (who.companyIds() != null && !persons.isEmpty()) {
            Set<Integer> reachable = documents.personsInCompanies(persons, who.companyIds());
            persons = persons.stream().filter(reachable::contains).toList();
        }
        String source = in.source() == null ? Source.MANUAL.stored() : Source.storedOf(in.source());
        DocumentInput doc = new DocumentInput(
                in.title(),
                in.description(),
                source,
                null,
                in.fileName(),
                in.position(),
                in.periodStart(),
                in.periodEnd(),
                in.companyId());
        CreatedDocument created = createDocument(doc, in.file(), persons, null, who);
        return new PublishResultDTO(
                created.id(),
                created.recipientCount(),
                "Documento publicado para " + created.recipientCount() + " colaborador(es) assinarem no app.");
    }

    /** the person ids sent, without empty/zero ones and repetitions, in the order sent */
    static List<Integer> validPersons(Collection<Integer> ids) {
        Set<Integer> out = new LinkedHashSet<>();
        if (ids != null) for (Integer id : ids) if (id != null && id != 0) out.add(id);
        return new ArrayList<>(out);
    }

    /**
     * Stores a document and one copy per employee (htmlByPerson: each copy with its own HTML, the closure time card).
     * The file comes converted (doc.file) or is converted now.
     */
    @Transactional
    public CreatedDocument createDocument(
            DocumentInput doc,
            ConvertRequestDTO upload,
            List<Integer> persons,
            Map<Integer, String> htmlByPerson,
            CredentialsDTO who) {
        String title = DocumentRenderService.trim(doc.title());
        if (title.length() > TITLE_MAX) title = title.substring(0, TITLE_MAX);
        if (title.isEmpty()) throw new BusinessException("Informe o título do documento.");
        if (persons.isEmpty() && htmlByPerson == null)
            throw new BusinessException("Escolha pelo menos um colaborador.");
        DocumentConversionService.Converted file = doc.file() != null ? doc.file() : conversion.convert(upload);
        int id = documents.insertDocument(newDocument(doc, title, file, who));
        List<Integer> recipients = htmlByPerson != null ? new ArrayList<>(htmlByPerson.keySet()) : persons;
        for (Integer personId : recipients)
            documents.insertSignature(id, personId, htmlByPerson != null ? htmlByPerson.get(personId) : null);
        log.info("Document {} published by {} for {} employee(s)", id, who.login(), recipients.size());
        return new CreatedDocument(id, recipients.size());
    }

    private static DocumentsDAO.NewDocument newDocument(
            DocumentInput doc, String title, DocumentConversionService.Converted file, CredentialsDTO who) {
        boolean pdf = DocumentValues.TYPE_PDF.equals(file.type());
        boolean html = DocumentValues.TYPE_HTML.equals(file.type());
        PositionDTO pos = doc.position() == null ? new PositionDTO(null, null, null, null, null, null) : doc.position();
        byte[] hashed = file.pdf() != null
                ? file.pdf()
                : (file.html() == null ? "" : file.html()).getBytes(StandardCharsets.UTF_8);
        String createdBy = who.login();
        if (createdBy != null && createdBy.length() > CREATED_BY_MAX)
            createdBy = createdBy.substring(0, CREATED_BY_MAX);
        return new DocumentsDAO.NewDocument(
                title,
                emptyToNull(doc.description()),
                file.type(),
                doc.source() == null ? Source.MANUAL.stored() : doc.source(),
                file.pdf(),
                emptyToNull(doc.fileName()),
                emptyToNull(file.html()),
                pdf ? (pos.page() == null ? -1 : pos.page()) : null,
                pdf ? fraction(pos.x(), 0.6) : null,
                pdf ? fraction(pos.y(), 0.85) : null,
                pdf ? fraction(pos.w(), 0.3) : null,
                pdf ? fraction(pos.h(), 0.08) : null,
                html
                        ? (HtmlPosition.MARKER.api().equals(pos.html())
                                ? HtmlPosition.MARKER.stored()
                                : HtmlPosition.END.stored())
                        : null,
                doc.periodStart(),
                doc.periodEnd(),
                doc.companyId(),
                createdBy,
                HashUtils.sha256Hex(hashed));
    }

    /** a fraction of the page (0..1); missing or not a number = the default */
    static Float fraction(Double v, double fallback) {
        double x = v == null || !Double.isFinite(v) ? fallback : Math.max(0, Math.min(1, v));
        return (float) x;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /* ---------------------------------------------------------------- lists */
    @Transactional(readOnly = true)
    public List<DocumentPersonDTO> persons(CredentialsDTO who) {
        return documents.activePersons(who.companyIds());
    }

    @Transactional(readOnly = true)
    public List<DocumentSummaryDTO> list(CredentialsDTO who) {
        return documents.documents(who.companyIds());
    }

    @Transactional(readOnly = true)
    public DocumentsPanelDTO panel(CredentialsDTO who) {
        List<Integer> c = who.companyIds();
        return new DocumentsPanelDTO(
                documents.panelTotals(c),
                documents.panelByPeriod(c),
                documents.panelByDocument(c),
                documents.panelPending(c),
                documents.panelRecent(c),
                documents.panelDays(c));
    }

    @Transactional(readOnly = true)
    public DocumentDetailDTO detail(int id, CredentialsDTO who) {
        checkDocumentScope(id, who, false);
        DocumentDTO d = documents.document(id);
        if (d == null) throw new NotFoundException(NOT_FOUND);
        return new DocumentDetailDTO(d, documents.documentSignatures(d.id(), who.companyIds()));
    }

    /*
     * A restricted user only reaches documents with a copy for his companies (404 otherwise); archiving or deleting
     * needs every copy in his companies.
     */
    void checkDocumentScope(int id, CredentialsDTO who, boolean allCopies) {
        if (who.companyIds() == null) return;
        DocumentsDAO.Scope s = documents.scope(id, who.companyIds());
        if (s == null || s.mine() == 0) throw new NotFoundException(NOT_FOUND);
        if (allCopies && s.mine() < s.total())
            throw new ForbiddenException(
                    "Este documento também foi enviado a colaboradores de empresas que você não acessa: só quem acessa"
                            + " todas pode arquivá-lo.",
                    "COMPANY_FORBIDDEN");
    }

    /* ---------------------------------------------------------------- archive and delete */
    /** archives (leaves the lists and the app; nothing is deleted) */
    @Transactional
    public void archive(int id, CredentialsDTO who) {
        checkDocumentScope(id, who, true);
        documents.archive(id);
        log.info("Document {} archived by {}", id, who.login());
    }

    /** deletes for good, only a document nobody signed (a signature is proof and stays: archive it instead) */
    @Transactional
    public MessageDTO delete(int id, CredentialsDTO who) {
        checkDocumentScope(id, who, true);
        if (!documents.lockDocument(id)) throw new NotFoundException(NOT_FOUND);
        int signed = documents.signedCount(id);
        if (signed > 0)
            throw new BusinessException(
                    "Este documento já tem " + signed
                            + " assinatura(s): elas são prova e ficam guardadas. Use Arquivar para tirá-lo das listas e do app.");
        documents.deleteDocument(id);
        log.info("Document {} deleted by {}", id, who.login());
        return new MessageDTO("Documento excluído.");
    }

    /* ---------------------------------------------------------------- files */
    @Transactional(readOnly = true)
    public DocumentFileDTO original(int id, CredentialsDTO who) {
        checkDocumentScope(id, who, false);
        DocumentsDAO.Original d = documents.original(id);
        if (d == null) throw new NotFoundException(NOT_FOUND);
        if (DocumentValues.TYPE_PDF.equals(d.type()))
            return new DocumentFileDTO("application/pdf", null, d.file() == null ? new byte[0] : d.file());
        String body = d.html() == null || d.html().isEmpty()
                ? "<p><i>(conteúdo personalizado por colaborador)</i></p>"
                : d.html();
        return new DocumentFileDTO(
                "text/html; charset=utf-8", null, render.htmlPage(body, "").getBytes(StandardCharsets.UTF_8));
    }

    /** a copy the caller reaches (404 none, 403 another company) */
    SignatureRow visibleSignature(int signatureId, CredentialsDTO who) {
        SignatureRow a = documents.signature(signatureId);
        if (a == null) throw new NotFoundException(NOT_FOUND);
        if (!who.canReachCompany(a.companyId()))
            throw new ForbiddenException("Sem acesso a este colaborador.", "COMPANY_FORBIDDEN");
        return a;
    }

    /** item photo (JPEG taken at signing), signature (PNG) or file (the signed PDF/HTML) */
    @Transactional(readOnly = true)
    public DocumentFileDTO signatureItem(int signatureId, String item, CredentialsDTO who) {
        SignatureRow a = visibleSignature(signatureId, who);
        return switch (item) {
            case "photo" -> {
                if (a.photo() == null) throw new NotFoundException("Sem foto.");
                yield new DocumentFileDTO("image/jpeg", null, a.photo());
            }
            case "signature" -> {
                if (a.signature() == null) throw new NotFoundException("Sem assinatura.");
                yield new DocumentFileDTO("image/png", null, a.signature());
            }
            default -> render.signedFile(a);
        };
    }

    /* ---------------------------------------------------------------- search */
    /** filter options: only what appears in the documents, by name */
    @Transactional(readOnly = true)
    public DocumentFiltersDTO filters(CredentialsDTO who) {
        List<DocumentsDAO.FilterRow> rows = documents.filterOptions(who.companyIds());
        return new DocumentFiltersDTO(
                options(rows, DocumentsDAO.FilterRow::companyId, DocumentsDAO.FilterRow::company),
                options(rows, DocumentsDAO.FilterRow::departmentId, DocumentsDAO.FilterRow::department),
                options(rows, DocumentsDAO.FilterRow::jobTitleId, DocumentsDAO.FilterRow::jobTitle));
    }

    private static List<FilterOptionDTO> options(
            List<DocumentsDAO.FilterRow> rows,
            Function<DocumentsDAO.FilterRow, Integer> id,
            Function<DocumentsDAO.FilterRow, String> name) {
        Map<Integer, FilterOptionDTO> m = new LinkedHashMap<>();
        for (DocumentsDAO.FilterRow r : rows) {
            Integer k = id.apply(r);
            if (k != null && k != 0) m.put(k, new FilterOptionDTO(k, name.apply(r)));
        }
        Collator pt = Collator.getInstance(Locale.of("pt", "BR"));
        List<FilterOptionDTO> l = new ArrayList<>(m.values());
        l.sort(Comparator.comparing(o -> o.name() == null ? "" : o.name(), pt));
        return l;
    }

    @Transactional(readOnly = true)
    public DocumentSearchResultDTO search(DocumentSearchFilterDTO filter, CredentialsDTO who) {
        List<SignatureSearchItemDTO> r = documents.search(searchFilter(filter), who.companyIds(), SEARCH_LIMIT + 1);
        return new DocumentSearchResultDTO(r.subList(0, Math.min(SEARCH_LIMIT, r.size())), r.size() > SEARCH_LIMIT);
    }

    /** the filter of the screen as the DAO uses it (texts without accents, stored values, valid dates only) */
    static DocumentsDAO.SearchFilter searchFilter(DocumentSearchFilterDTO f) {
        if (f == null) return DocumentsDAO.SearchFilter.NONE;
        String person = DocumentRenderService.trim(f.person());
        String title = DocumentRenderService.trim(f.document());
        boolean digits = DIGITS.matcher(person).find();
        return new DocumentsDAO.SearchFilter(
                !person.isEmpty() && digits ? person : null,
                !person.isEmpty() && !digits ? plainUpper(person) : null,
                f.companyId(),
                f.departmentId(),
                f.jobTitleId(),
                title.isEmpty() ? null : plainUpper(title),
                "signed".equals(f.status()) ? Boolean.TRUE : "pending".equals(f.status()) ? Boolean.FALSE : null,
                f.source() == null || f.source().isEmpty() ? null : Source.storedOf(f.source()),
                DateUtils.parseIsoOrNull(f.from()),
                DateUtils.parseIsoOrNull(f.to()));
    }

    /** upper case without accents (the database side does the same with translate) */
    static String plainUpper(String s) {
        return Normalizer.normalize(s.toUpperCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}
