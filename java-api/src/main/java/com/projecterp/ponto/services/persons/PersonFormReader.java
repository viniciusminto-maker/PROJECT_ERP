package com.projecterp.ponto.services.persons;

import com.projecterp.ponto.dao.persons.LookupsDAO;
import com.projecterp.ponto.dao.persons.PersonsDAO;
import com.projecterp.ponto.dtos.persons.PersonSaveDTO;
import com.projecterp.ponto.enums.LookupType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/*
 * The person form rules: required fields, badge (digits, up to 18, unique), dates, monthly base, CPF and the double
 * link (the same CPF in other active records needs "double link" with a number 1..9, stored as the 12th digit), the
 * codes of the linked registrations and the contact data. Also the warning about the double link after saving.
 */
@Component
@RequiredArgsConstructor
public class PersonFormReader {
    static final int MAX_NAME = 100;
    static final int MAX_BADGE_DIGITS = 18;
    static final int MAX_EMAIL = 100;
    static final int MAX_PHONE = 15;
    static final int AREA_CODE = 2;
    static final int MAX_NICKNAME = 30;
    static final int MAX_LINK_NUMBER = 9;
    static final int MAX_CATEGORY = 3;

    /** monthly base sent in hours; this much or more is already in minutes */
    static final double MINUTES_THRESHOLD = 1000;

    static final double DEFAULT_MONTHLY_HOURS = 220;

    private static final Pattern ISO = Pattern.compile("^(\\d{4})-(\\d{2})-(\\d{2})");
    private static final Pattern BR = Pattern.compile("^(\\d{2})/(\\d{2})/(\\d{4})$");
    private static final Pattern SEX = Pattern.compile("^[FM]$", Pattern.CASE_INSENSITIVE);
    private static final Pattern LEADING_INT = Pattern.compile("^\\s*([+-]?\\d+)");

    private final PersonsDAO persons;
    private final LookupsDAO lookups;

    /** a record of the same CPF (link number "" when it has none) */
    public record LinkEntry(Integer id, String name, Long badge, String company, boolean dualLink, String linkNumber) {}

    /** a record without number and the number suggested for it */
    public record Suggested(LinkEntry entry, Integer number) {}

    /** the next free number and the records without a number (each with its suggestion) */
    public record Numbering(Integer suggestion, List<Suggested> withoutNumber) {}

    /** the form ready to save */
    public record PersonForm(
            PersonsDAO.PersonWrite person,
            PersonsDAO.DocumentsWrite documents,
            boolean dualLink,
            String cpf,
            String nickname) {

        /** "no CPF" + the double-link warning; null when there is nothing to say */
        public String warning(String dualLinkWarning) {
            List<String> l = new ArrayList<>();
            if (cpf == null) l.add("Colaborador sem CPF: as batidas dele não saem no AFD até o CPF ser informado.");
            if (dualLinkWarning != null && !dualLinkWarning.isEmpty()) l.add(dualLinkWarning);
            String s = String.join(" ", l);
            return s.isEmpty() ? null : s;
        }
    }

    /* ---------------- reading ---------------- */

    /** validates and resolves the form; currentId = 0 for a new person; withSchedule = the schedule is required */
    public PersonForm read(PersonSaveDTO b, int currentId, boolean withSchedule) {
        String name = TextUtils.trimTo(b.name(), MAX_NAME);
        String badge = CpfUtils.digits(b.badge());
        LocalDate admission = date(b.admissionDate());
        checkRequired(name, badge, admission);
        if (badge.length() > MAX_BADGE_DIGITS) throw new BusinessException("Crachá muito longo (máximo 18 dígitos).");
        long badgeNumber = Long.parseLong(badge);
        String owner = persons.badgeOwner(badgeNumber, currentId);
        if (owner != null) throw conflict("O crachá " + badge + " já é de " + owner + ".", null, null);
        LocalDate birth = date(b.birthDate());
        // a date-shaped birth date that is not a day (2026-02-30) failed in ::date before and saved nothing
        if (birth == null && dateShaped(b.birthDate())) throw new BusinessException("Data de nascimento inválida.");
        if (birth != null && birth.isAfter(admission))
            throw new BusinessException("A data de nascimento não pode ser depois da admissão.");
        boolean dual = Boolean.TRUE.equals(b.dualLink());
        String cpf = cpf(b.cpf(), dual, b.linkNumber(), currentId);
        String payroll = CpfUtils.digits(b.payrollCode());
        PersonsDAO.PersonWrite person = new PersonsDAO.PersonWrite(
                badgeNumber,
                payroll.isEmpty() ? badge : payroll,
                pis(b.pis()),
                name,
                id(LookupType.COMPANIES, b.companyCode()),
                id(LookupType.DEPARTMENTS, b.departmentCode()),
                id(LookupType.COST_CENTERS, b.costCenterCode()),
                id(LookupType.JOB_TITLES, b.jobTitleCode()),
                id(LookupType.SCHEDULES, b.scheduleCode()),
                id(LookupType.PARAMETERS, b.parameterCode()),
                id(LookupType.CALENDARS, b.calendarCode()),
                id(LookupType.LATE_TOLERANCES, b.lateToleranceCode()),
                id(LookupType.OVERTIME_TOLERANCES, b.overtimeToleranceCode()),
                id(LookupType.LOCATIONS, b.locationCode()),
                admission,
                b.salary(),
                monthlyMinutes(b.monthlyHours()),
                b.category() != null && b.category() >= 0 && b.category() <= MAX_CATEGORY ? b.category() : 0);
        checkLinked(person, withSchedule);
        PersonsDAO.DocumentsWrite docs = new PersonsDAO.DocumentsWrite(
                cpf == null ? "" : cpf,
                b.sex() != null && SEX.matcher(b.sex()).find() ? b.sex().toUpperCase(Locale.ROOT) : "M",
                birth,
                TextUtils.truncate(CpfUtils.digits(b.phoneAreaCode()), AREA_CODE),
                TextUtils.truncate(CpfUtils.digits(b.phone()), MAX_PHONE),
                TextUtils.truncate(CpfUtils.digits(b.mobileAreaCode()), AREA_CODE),
                TextUtils.truncate(CpfUtils.digits(b.mobile()), MAX_PHONE),
                TextUtils.trimTo(b.email(), MAX_EMAIL),
                Boolean.TRUE.equals(b.unhealthy()),
                Boolean.TRUE.equals(b.hazardous()));
        return new PersonForm(person, docs, dual, cpf, TextUtils.truncate(name.split(" ", -1)[0], MAX_NICKNAME));
    }

    private static void checkRequired(String name, String badge, LocalDate admission) {
        List<String> missing = new ArrayList<>();
        if (name.isEmpty()) missing.add("nome");
        if (badge.isEmpty()) missing.add("crachá");
        if (admission == null) missing.add("admissão");
        if (!missing.isEmpty()) throw new BusinessException("Preencha: " + String.join(", ", missing) + ".");
    }

    /** the linked registrations the screen requires (the schedule only on create) */
    private static void checkLinked(PersonsDAO.PersonWrite w, boolean withSchedule) {
        List<String> missing = new ArrayList<>();
        if (w.companyId() == null) missing.add("empresa");
        if (w.departmentId() == null) missing.add("departamento");
        if (w.costCenterId() == null) missing.add("centro de custo");
        if (w.jobTitleId() == null) missing.add("cargo");
        if (withSchedule && w.scheduleId() == null) missing.add("horário");
        if (w.parameterId() == null) missing.add("parâmetro");
        if (!missing.isEmpty()) throw new BusinessException("Escolha: " + String.join(", ", missing) + ".");
    }

    /**
     * the CPF to store: 11 digits (left zeros), or the link number + CPF with the double link; refuses a CPF already
     * active in another record without the double link (409 with the suggested number)
     */
    private String cpf(String value, boolean dual, Integer linkNumber, int currentId) {
        String cpf = padCpf(CpfUtils.last11(value));
        if (!dual && CpfUtils.isUsableKey(cpf)) refuseCpfInUse(cpf, currentId);
        if (!dual) return cpf;
        if (!CpfUtils.isUsableKey(cpf))
            throw new BusinessException("Duplo vínculo exige o CPF da pessoa (é ele que liga os vínculos).");
        if (linkNumber == null || linkNumber < 1 || linkNumber > MAX_LINK_NUMBER)
            throw new BusinessException("Escolha o número do vínculo (1 a 9).");
        String full = linkNumber + cpf;
        PersonsDAO.CpfOwnerRow used = persons.linkInUse(full, currentId);
        if (used != null)
            throw conflict(
                    "O vínculo " + linkNumber + " deste CPF já é usado no crachá " + used.badge() + " (" + used.name()
                            + "). Escolha outro número.",
                    null,
                    null);
        return full;
    }

    private void refuseCpfInUse(String cpf, int currentId) {
        List<LinkEntry> others = othersWithCpf(cpf, currentId);
        if (others.isEmpty()) return;
        Numbering n = numberLinks(others);
        List<String> where = new ArrayList<>();
        for (LinkEntry o : others)
            where.add(companyOr(o.company()) + " (crachá " + o.badge() + " – " + o.name()
                    + (o.linkNumber().isEmpty() ? "" : ", vínculo " + o.linkNumber()) + ")");
        List<String> adjust = new ArrayList<>();
        for (Suggested s : n.withoutNumber()) adjust.add("crachá " + s.entry().badge() + " com o nº " + s.number());
        String also = adjust.isEmpty() ? "" : " Marque também \"Duplo vínculo\" em " + String.join(" e ", adjust) + ".";
        throw conflict(
                "Este CPF já está cadastrado em: " + String.join(", ", where)
                        + ". Se é a mesma pessoa em outro vínculo, marque \"Duplo vínculo\" com o nº " + n.suggestion()
                        + " neste cadastro." + also,
                "dualLink",
                n.suggestion());
    }

    private static ConflictException conflict(String message, String field, Integer suggestion) {
        Map<String, Object> details = null;
        if (field != null) {
            details = new LinkedHashMap<>();
            details.put("field", field);
            details.put("suggestion", suggestion);
        }
        return new ConflictException(message, "DUPLICATED", details);
    }

    private Integer id(LookupType type, String code) {
        Integer c = leadingInt(code);
        return c == null ? null : lookups.idByCode(type, c);
    }

    /* ---------------- CPF links ---------------- */

    /** the other active records of a CPF key */
    public List<LinkEntry> othersWithCpf(String cpfKey, int excludeId) {
        List<LinkEntry> out = new ArrayList<>();
        for (PersonsDAO.CpfOwnerRow r : persons.othersWithCpf(cpfKey, excludeId))
            out.add(new LinkEntry(
                    r.id(), r.name(), r.badge(), r.company(), r.dualLink(), CpfUtils.linkNumber(r.cpfDigits())));
        return out;
    }

    /** suggests the free numbers (1..9) to the records without one, then the next free one for this record */
    public static Numbering numberLinks(List<LinkEntry> entries) {
        Set<String> used = new HashSet<>();
        for (LinkEntry e : entries) if (!e.linkNumber().isEmpty()) used.add(e.linkNumber());
        List<Suggested> without = new ArrayList<>();
        for (LinkEntry e : entries) if (e.linkNumber().isEmpty()) without.add(new Suggested(e, free(used)));
        return new Numbering(free(used), without);
    }

    private static Integer free(Set<String> used) {
        for (int n = 1; n <= MAX_LINK_NUMBER; n++) if (used.add(String.valueOf(n))) return n;
        return null;
    }

    /**
     * marks the double link and returns the warning: the CPF active elsewhere without the double link, or the other
     * records that still need the double link with a number; null when everything is consistent
     */
    public String saveDualLink(int id, PersonForm f) {
        persons.setDualLink(id, f.dualLink());
        String key = CpfUtils.last11(f.cpf() == null ? "" : f.cpf());
        if (!CpfUtils.isUsableKey(key)) return null;
        List<LinkEntry> others = othersWithCpf(key, id);
        if (others.isEmpty())
            return f.dualLink() ? "Marcado como duplo vínculo, mas não há outro cadastro ativo com este CPF." : null;
        if (!f.dualLink()) {
            List<String> where = new ArrayList<>();
            for (LinkEntry o : others) where.add(companyOr(o.company()) + " (crachá " + o.badge() + ")");
            return "Este CPF também está ativo em: " + String.join(", ", where)
                    + ". Se for a mesma pessoa, marque \"Duplo vínculo\" nos dois cadastros.";
        }
        List<LinkEntry> entries = new ArrayList<>();
        for (LinkEntry o : others) if (o.dualLink() && !o.linkNumber().isEmpty()) entries.add(o);
        String own = CpfUtils.linkNumber(f.cpf());
        if (!own.isEmpty()) entries.add(new LinkEntry(id, null, null, null, true, own));
        for (LinkEntry o : others)
            if (!(o.dualLink() && !o.linkNumber().isEmpty()))
                entries.add(new LinkEntry(o.id(), o.name(), o.badge(), o.company(), o.dualLink(), ""));
        List<Suggested> pending = numberLinks(entries).withoutNumber();
        if (pending.isEmpty()) return null;
        List<String> p = new ArrayList<>();
        for (Suggested s : pending)
            p.add(companyOr(s.entry().company()) + " (crachá " + s.entry().badge() + ") com o nº " + s.number());
        return "Marque \"Duplo vínculo\" também em: " + String.join(", ", p) + ".";
    }

    private static String companyOr(String company) {
        return company == null || company.isEmpty() ? "empresa" : company;
    }

    /* ---------------- values ---------------- */

    /** the integer at the start of the text (like parseInt); null when there is none */
    static Integer leadingInt(String value) {
        if (value == null) return null;
        Matcher m = LEADING_INT.matcher(value);
        if (!m.find()) return null;
        try {
            return Integer.valueOf(m.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** yyyy-mm-dd (at the start) or dd/mm/yyyy; null when empty or not a valid day */
    static LocalDate date(String value) {
        String s = value == null ? "" : value.trim();
        if (ISO.matcher(s).find()) return DateUtils.parseIsoOrNull(s.substring(0, 10));
        return BR.matcher(s).find() ? DateUtils.parseBrOrNull(s.substring(0, 10)) : null;
    }

    /** yyyy-mm-dd (at the start) or dd/mm/yyyy, valid day or not */
    static boolean dateShaped(String value) {
        String s = value == null ? "" : value.trim();
        return ISO.matcher(s).find() || BR.matcher(s).find();
    }

    /** 11 digits with left zeros; null when empty */
    static String padCpf(String digits) {
        return digits.isEmpty() ? null : "0".repeat(Math.max(0, 11 - digits.length())) + digits;
    }

    /** the last 11 PIS digits with left zeros; null when empty or only zeros */
    static Long pis(String value) {
        String d = CpfUtils.digits(value);
        if (d.isEmpty() || d.matches("0+")) return null;
        return Long.valueOf(d.length() > 11 ? d.substring(d.length() - 11) : d);
    }

    /** hours (comma accepted) -> minutes; 1000 or more is already minutes; empty or invalid = 220 h */
    static int monthlyMinutes(String value) {
        String s = value == null ? "" : value.trim().replaceFirst(",", ".");
        double hours;
        try {
            hours = s.isEmpty() ? DEFAULT_MONTHLY_HOURS : Double.parseDouble(s);
        } catch (NumberFormatException e) {
            hours = DEFAULT_MONTHLY_HOURS;
        }
        return (int) Math.round(hours >= MINUTES_THRESHOLD ? hours : hours * 60);
    }
}
