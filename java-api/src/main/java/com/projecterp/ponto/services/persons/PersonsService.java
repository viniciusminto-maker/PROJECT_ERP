package com.projecterp.ponto.services.persons;

import com.projecterp.ponto.dao.persons.PersonsDAO;
import com.projecterp.ponto.dtos.persons.CpfLinkDTO;
import com.projecterp.ponto.dtos.persons.CpfLinksDTO;
import com.projecterp.ponto.dtos.persons.PersonDetailDTO;
import com.projecterp.ponto.dtos.persons.PersonListItemDTO;
import com.projecterp.ponto.dtos.persons.PersonPageDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveResultDTO;
import com.projecterp.ponto.dtos.persons.PersonSearchResultDTO;
import com.projecterp.ponto.dtos.persons.PersonSuggestionsDTO;
import com.projecterp.ponto.dtos.persons.UnnumberedLinkDTO;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PersonSearchRanking;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Registrations -> Persons: the list (filters, sort, text search by similarity), the edit form, the defaults of a new
 * person, the other records of a CPF (double link), create and save, and the search by badge or CPF. The form rules are
 * in PersonFormReader; every route that names a person or a company goes through the company scope.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PersonsService {
    /** list page size: default and maximum */
    static final int DEFAULT_PAGE_SIZE = 30;

    static final int MAX_PAGE_SIZE = 200;

    /** a text search keeps up to this many characters */
    static final int MAX_QUERY = 100;

    /** default monthly hours of a new person */
    static final long DEFAULT_MONTHLY_HOURS = 220;

    private final PersonsDAO persons;
    private final PersonFormReader forms;
    private final CompanyScopeService scope;

    /* ---------------- list ---------------- */

    /** the list query: page (from 1), page size (1..200), text, status all|active|dismissed, face with|without, sort */
    public record ListQuery(
            Integer page, Integer pageSize, String q, String status, String face, String sort, String dir) {}

    @Transactional(readOnly = true)
    public PersonPageDTO list(ListQuery query, CredentialsDTO who) {
        int page = Math.max(1, query.page() == null ? 1 : query.page());
        int size =
                Math.min(MAX_PAGE_SIZE, Math.max(1, query.pageSize() == null ? DEFAULT_PAGE_SIZE : query.pageSize()));
        String q = TextUtils.trimTo(query.q(), MAX_QUERY);
        PersonsDAO.ListFilter filter = new PersonsDAO.ListFilter(who.companyIds(), query.status(), query.face());
        String sort = PersonsDAO.isSortable(query.sort()) ? query.sort() : null;
        boolean desc = "desc".equalsIgnoreCase(query.dir());
        int offset = (page - 1) * size;
        int total;
        List<PersonListItemDTO> items;
        if (q.isEmpty()) {
            total = persons.countPersons(filter);
            items = persons.page(filter, null, sort, desc, size, offset);
        } else {
            List<Integer> ranked = rank(q, filter);
            total = ranked.size();
            items = sort != null
                    ? persons.page(filter, ranked, sort, desc, size, offset)
                    : inRankOrder(filter, ranked.subList(Math.min(offset, total), Math.min(offset + size, total)));
        }
        int pages = (int) Math.ceil((double) total / size);
        return new PersonPageDTO(page, size, total, pages == 0 ? 1 : pages, items);
    }

    private List<Integer> rank(String q, PersonsDAO.ListFilter filter) {
        List<PersonSearchRanking.Candidate> candidates = new ArrayList<>();
        for (PersonsDAO.SearchCandidate c : persons.searchCandidates(filter))
            candidates.add(new PersonSearchRanking.Candidate(
                    c.id(), c.name(), c.badge() == null ? null : String.valueOf(c.badge()), c.payrollCode(), c.cpf()));
        return PersonSearchRanking.rank(q, candidates);
    }

    private List<PersonListItemDTO> inRankOrder(PersonsDAO.ListFilter filter, List<Integer> ids) {
        if (ids.isEmpty()) return List.of();
        Map<Integer, Integer> position = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) position.put(ids.get(i), i);
        List<PersonListItemDTO> rows = new ArrayList<>(persons.rowsOf(filter, ids));
        rows.sort(Comparator.comparing(r -> position.get(r.id())));
        return rows;
    }

    /* ---------------- edit form ---------------- */

    @Transactional(readOnly = true)
    public PersonDetailDTO detail(int id, CredentialsDTO who) {
        scope.checkPerson(who, id);
        PersonsDAO.PersonEditRow r = persons.forEdit(id);
        if (r == null) throw new NotFoundException("não encontrada");
        String cpf = r.cpf() == null ? "" : r.cpf();
        return new PersonDetailDTO(
                r.id(),
                r.name() == null ? "" : r.name(),
                text(r.badge()),
                text(r.payrollCode()),
                text(r.pis()),
                code(r.companyCode()),
                code(r.departmentCode()),
                code(r.costCenterCode()),
                code(r.jobTitleCode()),
                code(r.scheduleCode()),
                code(r.parameterCode()),
                code(r.calendarCode()),
                code(r.lateToleranceCode()),
                code(r.overtimeToleranceCode()),
                code(r.locationCode()),
                date(r.admission()),
                r.salary(),
                r.category() == null ? 0 : r.category(),
                r.monthlyMinutes() == null
                        ? null
                        : BigDecimal.valueOf(r.monthlyMinutes())
                                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP)
                                .doubleValue(),
                date(r.birth()),
                CpfUtils.last11(cpf),
                CpfUtils.linkNumber(cpf),
                r.sex() == null || r.sex().isEmpty() ? "M" : r.sex(),
                orEmpty(r.phoneAreaCode()),
                orEmpty(r.phone()),
                orEmpty(r.mobileAreaCode()),
                orEmpty(r.mobile()),
                orEmpty(r.email()),
                Boolean.TRUE.equals(r.unhealthy()),
                Boolean.TRUE.equals(r.hazardous()),
                r.dualLink());
    }

    private static String text(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String code(Object v) {
        return v == null ? null : String.valueOf(v);
    }

    private static String orEmpty(String v) {
        return v == null ? "" : v;
    }

    private static String date(LocalDateTime v) {
        return v == null ? "" : v.toLocalDate().toString();
    }

    /* ---------------- defaults of a new person ---------------- */

    @Transactional(readOnly = true)
    public PersonSuggestionsDTO suggestions(CredentialsDTO who) {
        var companies = who.companyIds();
        String badge = String.valueOf(nextBadge());
        Integer base = persons.mostUsedMonthlyBase(companies);
        String ddd = persons.mostUsedAreaCode(companies);
        PersonsDAO.UsualCodes c = persons.mostUsedCodes(companies);
        return new PersonSuggestionsDTO(
                code(c.company()),
                code(c.department()),
                code(c.costCenter()),
                code(c.jobTitle()),
                code(c.schedule()),
                code(c.parameter()),
                code(c.calendar()),
                code(c.lateTolerance()),
                code(c.overtimeTolerance()),
                badge,
                badge,
                base != null && base != 0 ? Math.round(base / 60.0) : DEFAULT_MONTHLY_HOURS,
                ddd == null ? "" : ddd,
                ddd == null ? "" : ddd);
    }

    /** the first free badge after the highest usual one (outliers above 10x the median ignored) */
    long nextBadge() {
        Set<Long> used = persons.badgesInUse();
        long next = persons.highestUsualBadge() + 1;
        while (used.contains(next)) next++;
        return next;
    }

    /* ---------------- CPF and double link ---------------- */

    @Transactional(readOnly = true)
    public CpfLinksDTO cpfLinks(String cpf, Integer personId, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        String key = CpfUtils.last11(cpf);
        if (!CpfUtils.isUsableKey(key)) return new CpfLinksDTO(List.of(), null, List.of());
        List<PersonFormReader.LinkEntry> others =
                forms.othersWithCpf(key, personId == null || personId <= 0 ? 0 : personId);
        PersonFormReader.Numbering n = others.isEmpty()
                ? new PersonFormReader.Numbering(null, List.of())
                : PersonFormReader.numberLinks(others);
        List<CpfLinkDTO> out = new ArrayList<>();
        for (PersonFormReader.LinkEntry o : others)
            out.add(new CpfLinkDTO(o.id(), o.name(), o.badge(), o.company(), o.dualLink(), o.linkNumber()));
        List<UnnumberedLinkDTO> without = new ArrayList<>();
        for (PersonFormReader.Suggested s : n.withoutNumber())
            without.add(new UnnumberedLinkDTO(s.entry().badge(), s.entry().company(), s.number()));
        return new CpfLinksDTO(out, n.suggestion(), without);
    }

    /* ---------------- create and save ---------------- */

    @Transactional
    public PersonSaveResultDTO create(PersonSaveDTO body, CredentialsDTO who) {
        scope.checkCompanyCode(who, PersonFormReader.leadingInt(body.companyCode()));
        PersonFormReader.PersonForm f = forms.read(body, 0, true);
        scope.checkCompany(who, f.person().companyId()); // the company that is stored, not only the code
        int id = persons.insert(f.person());
        saveDetails(id, f);
        String warning = f.warning(forms.saveDualLink(id, f));
        log.info("Person {} created by {}", id, who.login());
        return new PersonSaveResultDTO(id, warning);
    }

    @Transactional
    public PersonSaveResultDTO update(int id, PersonSaveDTO body, CredentialsDTO who) {
        scope.checkPerson(who, id);
        scope.checkCompanyCode(who, PersonFormReader.leadingInt(body.companyCode()));
        if (!persons.personExists(id)) throw new NotFoundException("Colaborador não encontrado.");
        PersonFormReader.PersonForm f = forms.read(body, id, false);
        scope.checkCompany(who, f.person().companyId()); // the company that is stored, not only the code
        persons.update(id, f.person());
        saveDetails(id, f);
        String warning = f.warning(forms.saveDualLink(id, f));
        log.info("Person {} saved by {}", id, who.login());
        return new PersonSaveResultDTO(id, warning);
    }

    private void saveDetails(int id, PersonFormReader.PersonForm f) {
        if (persons.hasDocuments(id)) persons.updateDocuments(id, f.documents());
        else persons.insertDocuments(id, f.documents(), f.nickname());
    }

    /* ---------------- search by badge or CPF ---------------- */

    @Transactional(readOnly = true)
    public PersonSearchResultDTO search(String badge, String cpf, CredentialsDTO who) {
        String b = badge == null ? "" : badge.trim();
        String digits = CpfUtils.digits(cpf);
        if (b.isEmpty() && digits.isEmpty()) throw new InvalidRequestException("informe crachá ou CPF");
        Long badgeNumber = b.matches("\\d{1,18}") ? Long.valueOf(b) : null;
        PersonSearchResultDTO found = persons.findByBadgeOrCpf(
                badgeNumber, digits.isEmpty() ? null : CpfUtils.last11(digits), who.companyIds());
        if (found == null) throw new NotFoundException("não encontrada");
        return found;
    }
}
