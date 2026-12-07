package com.projecterp.ponto.services.spreadsheets.sheets;

import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.optional;
import static com.projecterp.ponto.services.spreadsheets.SheetModel.Column.required;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.code;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.get;
import static com.projecterp.ponto.services.spreadsheets.SheetValues.norm;

import com.projecterp.ponto.dtos.persons.PersonDetailDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveDTO;
import com.projecterp.ponto.dtos.persons.PersonSaveResultDTO;
import com.projecterp.ponto.dtos.personsextra.WorkdaySaveDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.services.spreadsheets.Sheet;
import com.projecterp.ponto.services.spreadsheets.SheetLists;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Column;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Context;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Line;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Row;
import com.projecterp.ponto.services.spreadsheets.SheetModel.Saved;
import com.projecterp.ponto.services.spreadsheets.SheetModel.SheetException;
import com.projecterp.ponto.services.spreadsheets.SheetRoutes;
import com.projecterp.ponto.services.spreadsheets.SheetServices;
import com.projecterp.ponto.services.spreadsheets.SheetValues;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.Roles;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Persons (employees). Key: badge. The linked registrations (company, department, job title, schedule...) go by CODE; on
 * a change the empty columns keep what is registered. Dismissal, vacation and leaves: the person screen or General
 * maintenance.
 */
public final class PersonsSheet extends Sheet {
    private static final Column BADGE = required("Crachá", "badge", "só números (até 18)", "1001");
    private static final Column NAME = required("Nome", "name", "", "MARIA DA SILVA");
    private static final Column PAYROLL_CODE = optional("Folha", "payrollCode", "código na folha (vazio = crachá)", "");
    private static final Column CPF = optional("CPF", "cpf", "", "123.456.789-09");
    private static final Column PIS = optional("PIS", "pis", "", "");
    private static final Column ADMISSION_DATE = required("Admissão", "admissionDate", "dd/mm/aaaa", "01/02/2026");
    private static final Column BIRTH_DATE = optional("Nascimento", "birthDate", "dd/mm/aaaa", "");
    private static final Column SEX = optional("Sexo", "sex", "M ou F", "F");
    // the linked registrations, by code
    private static final Column COMPANY = linked("companyCode", "Empresa", true);
    private static final Column DEPARTMENT = linked("departmentCode", "Departamento", true);
    private static final Column COST_CENTER = linked("costCenterCode", "Centro de custo", true);
    private static final Column JOB_TITLE = linked("jobTitleCode", "Cargo", true);
    private static final Column SCHEDULE = linked("scheduleCode", "Horário", true);
    private static final Column PARAMETER = linked("parameterCode", "Parâmetro", true);
    private static final Column CALENDAR = linked("calendarCode", "Calendário", false);
    private static final Column LATE_TOLERANCE = linked("lateToleranceCode", "Tolerância de atraso", false);
    private static final Column OVERTIME_TOLERANCE = linked("overtimeToleranceCode", "Tolerância de hora extra", false);
    private static final Column LOCATION = linked("locationCode", "Localização", false);
    private static final Column CATEGORY =
            optional("Tipo", "category", "Mensalista, Horista, Estagiário ou Professor", "Mensalista");
    private static final Column MONTHLY_HOURS = optional("Base mensal (horas)", "monthlyHours", "padrão 220", "220");
    private static final Column SALARY = optional("Salário", "salary", "", "");
    private static final Column PHONE_AREA_CODE = optional("DDD telefone", "phoneAreaCode", "", "");
    private static final Column PHONE = optional("Telefone", "phone", "", "");
    private static final Column MOBILE_AREA_CODE = optional("DDD celular", "mobileAreaCode", "", "");
    private static final Column MOBILE = optional("Celular", "mobile", "", "");
    private static final Column EMAIL = optional("E-mail", "email", "", "");
    private static final Column UNHEALTHY = optional("Insalubridade", "unhealthy", "", "");
    private static final Column HAZARDOUS = optional("Periculosidade", "hazardous", "", "");
    private static final Column DUAL_LINK =
            optional("Duplo vínculo", "dualLink", "Sim ou Não (mesmo CPF em outro cadastro ativo)", "");
    private static final Column LINK_NUMBER = optional("Vínculo", "linkNumber", "1 a 9 (com duplo vínculo)", "");

    private static final String[] CATEGORIES = {"Mensalista", "Horista", "Estagiário", "Professor"};
    /** the schedule changes through the workday (from today on), with this validity type (H = schedule) */
    private static final String SCHEDULE_VALIDITY = "H";

    private final SheetServices s;

    public PersonsSheet(SheetServices s) {
        super(
                "persons",
                "Pessoas (colaboradores)",
                "Cadastros",
                "Chave: Crachá. Os cadastros ligados (empresa, departamento, cargo, horário...) vão pelo CÓDIGO. Ao alterar, as colunas vazias mantêm o que já está cadastrado. Desligamento, férias e afastamentos: pela tela da pessoa ou por Manutenção geral.",
                List.of(
                        BADGE,
                        NAME,
                        PAYROLL_CODE,
                        CPF,
                        PIS,
                        ADMISSION_DATE,
                        BIRTH_DATE,
                        SEX,
                        COMPANY,
                        DEPARTMENT,
                        COST_CENTER,
                        JOB_TITLE,
                        SCHEDULE,
                        PARAMETER,
                        CALENDAR,
                        LATE_TOLERANCE,
                        OVERTIME_TOLERANCE,
                        LOCATION,
                        CATEGORY,
                        MONTHLY_HOURS,
                        SALARY,
                        PHONE_AREA_CODE,
                        PHONE,
                        MOBILE_AREA_CODE,
                        MOBILE,
                        EMAIL,
                        UNHEALTHY,
                        HAZARDOUS,
                        DUAL_LINK,
                        LINK_NUMBER));
        this.s = s;
    }

    /** a linked registration: its code column ("Empresa (código)"), required or not */
    private static Column linked(String field, String caption, boolean required) {
        if (!required) return optional(caption + " (código)", field, "código do cadastro", "");
        String help = "código do cadastro de " + caption.toLowerCase(Locale.ROOT)
                + (field.equals("scheduleCode") ? " (ao alterar, troca a partir de hoje)" : "");
        return required(caption + " (código)", field, help, field.equals("companyCode") ? "1" : "");
    }

    @Override
    public String readRole() {
        return Roles.ROLE_PERSONS_READ;
    }

    @Override
    public String writeRole() {
        return Roles.ROLE_PERSONS_WRITE;
    }

    private PersonDetailDTO detail(Context x, int id) {
        return s.persons().detail(id, x.who());
    }

    @Override
    public List<Line> export(Context x) {
        List<Line> out = new ArrayList<>();
        for (Integer id : SheetLists.peopleByBadge(s, x).values()) {
            PersonDetailDTO p = detail(x, id);
            int category = p.category();
            out.add(new Line()
                    .set(BADGE, code(p.badge()))
                    .set(NAME, p.name())
                    .set(PAYROLL_CODE, p.payrollCode())
                    .set(CPF, p.cpf())
                    .set(PIS, p.pis())
                    .set(ADMISSION_DATE, SheetValues.brDate(p.admissionDate()))
                    .set(BIRTH_DATE, SheetValues.brDate(p.birthDate()))
                    .set(SEX, p.sex())
                    .set(COMPANY, code(p.companyCode()))
                    .set(DEPARTMENT, code(p.departmentCode()))
                    .set(COST_CENTER, code(p.costCenterCode()))
                    .set(JOB_TITLE, code(p.jobTitleCode()))
                    .set(SCHEDULE, code(p.scheduleCode()))
                    .set(PARAMETER, code(p.parameterCode()))
                    .set(CALENDAR, code(p.calendarCode()))
                    .set(LATE_TOLERANCE, code(p.lateToleranceCode()))
                    .set(OVERTIME_TOLERANCE, code(p.overtimeToleranceCode()))
                    .set(LOCATION, code(p.locationCode()))
                    .set(CATEGORY, category >= 0 && category < CATEGORIES.length ? CATEGORIES[category] : "")
                    .set(MONTHLY_HOURS, p.monthlyHours())
                    .set(SALARY, p.salary())
                    .set(PHONE_AREA_CODE, p.phoneAreaCode())
                    .set(PHONE, p.phone())
                    .set(MOBILE_AREA_CODE, p.mobileAreaCode())
                    .set(MOBILE, p.mobile())
                    .set(EMAIL, p.email())
                    .set(UNHEALTHY, SheetValues.yesNoText(p.unhealthy()))
                    .set(HAZARDOUS, SheetValues.yesNoText(p.hazardous()))
                    .set(DUAL_LINK, SheetValues.yesNoText(p.dualLink()))
                    .set(LINK_NUMBER, code(p.linkNumber())));
        }
        return out;
    }

    @Override
    public String keyOf(Row r) {
        return r.text(BADGE);
    }

    @Override
    public Set<String> existing(Context x) {
        Set<String> keys = new HashSet<>();
        for (String badge : SheetLists.peopleByBadge(s, x).keySet()) keys.add(norm(badge));
        return keys;
    }

    @Override
    protected Saved save(Context x, Row r) {
        SheetValues.require(r, BADGE);
        Integer id = SheetLists.peopleByBadge(s, x).get(r.text(BADGE));
        PersonDetailDTO current = id == null ? null : detail(x, id);
        Filled f = Filled.of(r);
        if (id == null) return create(x, r, f);
        int personId = id;
        PersonSaveDTO body = s.bridge().valid(body(r, f, current));
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.record(SheetRoutes.PERSONS, personId), body, () -> s.persons()
                .update(personId, body, x.who()));
        // the update does not change the schedule: the change goes through the workday, from today on
        String scheduleBefore = get(current, PersonDetailDTO::scheduleCode);
        if (r.has(SCHEDULE) && !code(scheduleBefore).equals(r.text(SCHEDULE))) {
            changeSchedule(x, personId, r.text(SCHEDULE));
            return Saved.updated("horário trocado a partir de hoje");
        }
        return Saved.UPDATED;
    }

    /**
     * The converted columns of the row (only the filled ones; the others are null), read as the person registration
     * always received them from the sheet (the text as it was): a salary with a decimal comma is no number and goes
     * empty, the link is the whole number at the start, and a filled unhealthy or hazardous column is "yes" whatever it
     * says.
     */
    private record Filled(
            String admissionDate,
            String birthDate,
            Double salary,
            Integer linkNumber,
            Boolean unhealthy,
            Boolean hazardous,
            Integer category,
            Boolean dualLink) {
        static Filled of(Row r) {
            String admission = r.has(ADMISSION_DATE) ? SheetValues.isoDate(r.text(ADMISSION_DATE), "Admissão") : null;
            String birth = r.has(BIRTH_DATE) ? SheetValues.isoDate(r.text(BIRTH_DATE), "Nascimento") : null;
            Double salary = r.has(SALARY) ? SheetValues.plainNumber(r.text(SALARY)) : null;
            Integer link = r.has(LINK_NUMBER) ? SheetValues.leadingInteger(r.text(LINK_NUMBER)) : null;
            Boolean unhealthy = r.has(UNHEALTHY) ? SheetValues.filled(r.text(UNHEALTHY)) : null;
            Boolean hazardous = r.has(HAZARDOUS) ? SheetValues.filled(r.text(HAZARDOUS)) : null;
            Integer category = r.has(CATEGORY) ? PersonsSheet.category(r.text(CATEGORY)) : null;
            Boolean dualLink = r.has(DUAL_LINK) ? SheetValues.yesNo(r.text(DUAL_LINK)) : null;
            return new Filled(admission, birth, salary, link, unhealthy, hazardous, category, dualLink);
        }
    }

    /** the filled columns over the registered person (none on a creation) */
    private static PersonSaveDTO body(Row r, Filled f, PersonDetailDTO c) {
        BigDecimal salary = r.has(SALARY) ? SheetValues.decimal(f.salary()) : get(c, PersonDetailDTO::salary);
        String monthlyHours =
                r.has(MONTHLY_HOURS) ? r.text(MONTHLY_HOURS) : SheetValues.text(get(c, PersonDetailDTO::monthlyHours));
        Integer linkNumber =
                r.has(LINK_NUMBER) ? f.linkNumber() : SheetValues.integer(get(c, PersonDetailDTO::linkNumber));
        return new PersonSaveDTO(
                r.textOr(NAME, get(c, PersonDetailDTO::name)),
                r.textOr(BADGE, get(c, PersonDetailDTO::badge)),
                r.textOr(PAYROLL_CODE, get(c, PersonDetailDTO::payrollCode)),
                r.textOr(PIS, get(c, PersonDetailDTO::pis)),
                r.textOr(COMPANY, get(c, PersonDetailDTO::companyCode)),
                r.textOr(DEPARTMENT, get(c, PersonDetailDTO::departmentCode)),
                r.textOr(COST_CENTER, get(c, PersonDetailDTO::costCenterCode)),
                r.textOr(JOB_TITLE, get(c, PersonDetailDTO::jobTitleCode)),
                r.textOr(SCHEDULE, get(c, PersonDetailDTO::scheduleCode)),
                r.textOr(PARAMETER, get(c, PersonDetailDTO::parameterCode)),
                r.textOr(CALENDAR, get(c, PersonDetailDTO::calendarCode)),
                r.textOr(LATE_TOLERANCE, get(c, PersonDetailDTO::lateToleranceCode)),
                r.textOr(OVERTIME_TOLERANCE, get(c, PersonDetailDTO::overtimeToleranceCode)),
                r.textOr(LOCATION, get(c, PersonDetailDTO::locationCode)),
                r.has(ADMISSION_DATE) ? f.admissionDate() : get(c, PersonDetailDTO::admissionDate),
                salary,
                r.has(CATEGORY) ? f.category() : get(c, PersonDetailDTO::category),
                monthlyHours,
                r.has(BIRTH_DATE) ? f.birthDate() : get(c, PersonDetailDTO::birthDate),
                r.textOr(CPF, get(c, PersonDetailDTO::cpf)),
                linkNumber,
                r.textOr(SEX, get(c, PersonDetailDTO::sex)),
                r.textOr(PHONE_AREA_CODE, get(c, PersonDetailDTO::phoneAreaCode)),
                r.textOr(PHONE, get(c, PersonDetailDTO::phone)),
                r.textOr(MOBILE_AREA_CODE, get(c, PersonDetailDTO::mobileAreaCode)),
                r.textOr(MOBILE, get(c, PersonDetailDTO::mobile)),
                r.textOr(EMAIL, get(c, PersonDetailDTO::email)),
                r.has(UNHEALTHY) ? f.unhealthy() : get(c, PersonDetailDTO::unhealthy),
                r.has(HAZARDOUS) ? f.hazardous() : get(c, PersonDetailDTO::hazardous),
                r.has(DUAL_LINK) ? f.dualLink() : get(c, PersonDetailDTO::dualLink));
    }

    private static int category(String text) {
        String t = norm(text);
        int found = -1;
        for (int j = 0; j < CATEGORIES.length; j++)
            if (norm(CATEGORIES[j]).startsWith(t) || t.startsWith(norm(CATEGORIES[j]))) found = j;
        if (t.matches("\\d")) found = Integer.parseInt(t);
        if (found < 0 || found >= CATEGORIES.length)
            throw new SheetException("Tipo: use Mensalista, Horista, Estagiário ou Professor.");
        return found;
    }

    private Saved create(Context x, Row r, Filled f) {
        SheetValues.require(r, NAME, ADMISSION_DATE);
        PersonSaveDTO body = s.bridge().valid(body(r, f, null));
        PersonSaveResultDTO saved = s.bridge().save(SheetRoutes.POST, SheetRoutes.PERSONS, body, () -> s.persons()
                .create(body, x.who()));
        if (saved.id() != null) SheetLists.peopleByBadge(s, x).put(r.text(BADGE), saved.id());
        return Saved.CREATED;
    }

    private void changeSchedule(Context x, int personId, String scheduleCode) {
        Integer scheduleId = SheetValues.idByCode(
                SheetLists.schedules(s, x), ScheduleSummaryDTO::code, ScheduleSummaryDTO::id, scheduleCode, "Horário");
        WorkdaySaveDTO body = s.bridge()
                .valid(new WorkdaySaveDTO(SCHEDULE_VALIDITY, scheduleId, null, DateUtils.today(), null, null));
        s.bridge().save(SheetRoutes.PUT, SheetRoutes.workday(personId), body, () -> s.workday()
                .changeFrom(personId, body, x.who()));
    }
}
