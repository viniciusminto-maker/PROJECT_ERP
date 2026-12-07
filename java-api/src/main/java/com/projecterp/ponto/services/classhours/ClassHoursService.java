package com.projecterp.ponto.services.classhours;

import com.projecterp.ponto.dao.classhours.ClassHoursDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dtos.classhours.ClassHourDTO;
import com.projecterp.ponto.dtos.classhours.ClassHourResultDTO;
import com.projecterp.ponto.dtos.classhours.ClassHourSaveDTO;
import com.projecterp.ponto.dtos.classhours.ClassLaunchDTO;
import com.projecterp.ponto.dtos.classhours.ClassLaunchResultDTO;
import com.projecterp.ponto.dtos.classhours.LinkablePersonDTO;
import com.projecterp.ponto.dtos.classhours.TeacherClassDTO;
import com.projecterp.ponto.dtos.classhours.TeacherDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Registrations -> Class hours (hs_tb_02020, as in the Saturno) and the classes of a teacher (hs_tb_01177): the class
 * period, what it is worth, tolerances, minimum presence, lateness rules, bonus and events; the teachers of a class hour
 * and the launch of classes by loose dates or by period + week days. The calculation reads the classes of the teacher
 * (date + sequence + class hour). A teacher is employee type 3.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClassHoursService {
    /** a launch covers at most this many days (13 months) */
    static final int MAX_LAUNCH_DAYS = 400;

    static final int MAX_CODE = 999_999;
    static final int MAX_MINUTES = 600;
    static final int MAX_DESCRIPTION = 80;
    static final BigDecimal MAX_BONUS_FACTOR = BigDecimal.valueOf(999);

    /** the audit text is cut at 500 characters */
    private static final int AUDIT_MAX = 500;

    private static final Pattern TIME = Pattern.compile("^([01]?\\d|2[0-3]):([0-5]\\d)$");

    private final ClassHoursDAO classHours;
    private final AuditDAO audit;
    private final CompanyScopeService scope;

    /* ---------------- class hours ---------------- */
    @Transactional(readOnly = true)
    public List<ClassHourDTO> list() {
        return classHours.list().stream().map(ClassHoursService::toDTO).toList();
    }

    @Transactional
    public ClassHourResultDTO create(ClassHourSaveDTO body) {
        ClassHoursDAO.ClassHourValues values = validate(body, 0);
        int id = classHours.insert(values);
        return new ClassHourResultDTO(id, "Hora-aula cadastrada.");
    }

    @Transactional
    public ClassHourResultDTO update(int id, ClassHourSaveDTO body) {
        ClassHoursDAO.ClassHourValues values = validate(body, id);
        if (classHours.update(id, values) == 0) throw new NotFoundException("Hora-aula não encontrada.");
        return new ClassHourResultDTO(id, "Hora-aula salva.");
    }

    /** refused while the class hour is in classes of teachers */
    @Transactional
    public ClassHourResultDTO delete(int id) {
        int used = classHours.usage(id);
        if (used > 0)
            throw new BusinessException(
                    "Esta hora-aula está em " + used + " aula(s) de professores: tire das aulas antes de excluir.");
        classHours.delete(id);
        return new ClassHourResultDTO(null, "Hora-aula excluída.");
    }

    /** who gives this class from today on: week days, first and last date */
    @Transactional(readOnly = true)
    public List<TeacherDTO> teachers(int id, CredentialsDTO who) {
        return classHours.teachers(id, who.companyIds()).stream()
                .map(r -> new TeacherDTO(
                        r.personId(),
                        r.name(),
                        r.badge(),
                        r.weekDays() == null ? List.of() : Arrays.asList(r.weekDays()),
                        r.first() == null ? null : r.first().toLocalDate().toString(),
                        r.last() == null ? null : r.last().toLocalDate().toString(),
                        r.classCount()))
                .toList();
    }

    /** who can be linked: active employees of the caller's companies, teachers first */
    @Transactional(readOnly = true)
    public List<LinkablePersonDTO> linkablePeople(CredentialsDTO who) {
        return classHours.linkablePeople(who.companyIds()).stream()
                .map(r -> new LinkablePersonDTO(r.personId(), r.name(), r.badge(), r.teacher()))
                .toList();
    }

    /* ---------------- classes of a teacher ---------------- */
    @Transactional(readOnly = true)
    public List<TeacherClassDTO> classesOf(int personId, String from, String until, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        LocalDate f = DateUtils.parseIsoOrThrow(from, () -> new BusinessException("Informe o período."));
        LocalDate u = DateUtils.parseIsoOrThrow(until, () -> new BusinessException("Informe o período."));
        return classHours.classesOf(personId, f, u).stream()
                .map(r -> new TeacherClassDTO(
                        r.id(),
                        r.date().toLocalDate().toString(),
                        r.sequence(),
                        r.classHourId(),
                        r.code(),
                        r.description(),
                        hhmm(r.startMinute()),
                        hhmm(r.endMinute())))
                .toList();
    }

    /** launches the classes (loose dates OR period + week days) */
    @Transactional
    public ClassLaunchResultDTO launch(int personId, ClassLaunchDTO body, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        TreeSet<LocalDate> dates = launchDates(body);
        List<Integer> wanted = distinct(body.classHourIds());
        if (wanted.isEmpty()) throw new BusinessException("Escolha as horas-aula.");
        ensureTeacher(personId, Boolean.TRUE.equals(body.makeTeacher()), who);
        List<Integer> bands = classHours.existingClassHours(wanted);
        if (bands.size() != wanted.size()) throw new BusinessException("Alguma hora-aula escolhida não existe mais.");
        int launched = 0;
        int replaced = 0;
        boolean replace = Boolean.TRUE.equals(body.replace());
        for (LocalDate d : dates) {
            if (replace) replaced += classHours.deleteDay(personId, d);
            int seq = classHours.maxSequence(personId, d);
            for (Integer band : bands) {
                if (classHours.classOnDay(personId, band, d)) continue;
                classHours.insertClass(personId, band, d, ++seq);
                launched++;
            }
            classHours.reorderDay(personId, d);
        }
        String message = launched + " aula(s) lançada(s)" + (replaced > 0 ? " (" + replaced + " substituída(s))" : "")
                + ". Recalcule o período no Tratamento de ponto para atualizar os eventos.";
        return new ClassLaunchResultDTO(launched, replaced, message);
    }

    /** one class (id) or the classes of a period (optionally of one class hour) */
    @Transactional
    public ClassHourResultDTO deleteClasses(
            int personId, Integer id, String from, String until, Integer classHourId, CredentialsDTO who) {
        scope.checkPerson(who, personId);
        int n;
        if (id != null) n = classHours.deleteClass(personId, id);
        else
            n = classHours.deletePeriod(
                    personId,
                    DateUtils.parseIsoOrThrow(from, () -> new BusinessException("Informe o período a limpar.")),
                    DateUtils.parseIsoOrThrow(until, () -> new BusinessException("Informe o período a limpar.")),
                    classHourId);
        return new ClassHourResultDTO(null, n + " aula(s) tirada(s). Recalcule o período no Tratamento de ponto.");
    }

    /* ---------------- steps ---------------- */
    private void ensureTeacher(int personId, boolean makeTeacher, CredentialsDTO who) {
        ClassHoursDAO.PersonRow p = classHours.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        if (p.type() == ClassHoursDAO.TEACHER_TYPE) return;
        if (!makeTeacher)
            throw new BusinessException(
                    "Aulas são só para o tipo de colaborador Professor (mude o tipo no cadastro e salve).");
        classHours.makeTeacher(personId);
        audit.log(
                who,
                "U",
                "HS_TB_01170",
                TextUtils.truncate("TIPO DE COLABORADOR -> PROFESSOR (VINCULO DE HORA-AULA): " + p.name(), AUDIT_MAX));
    }

    /** the loose dates, or every day of the period that falls on one of the week days */
    static TreeSet<LocalDate> launchDates(ClassLaunchDTO body) {
        TreeSet<LocalDate> dates = new TreeSet<>();
        for (String x : Objects.requireNonNullElse(body.dates(), List.<String>of())) {
            try {
                dates.add(LocalDate.parse(Objects.requireNonNullElse(x, "")));
            } catch (DateTimeParseException e) {
                throw new BusinessException("Data inválida: " + Objects.requireNonNullElse(x, ""));
            }
        }
        if (!dates.isEmpty()) {
            if (dates.first().plusDays(MAX_LAUNCH_DAYS).isBefore(dates.last()))
                throw new BusinessException("Lance no máximo 13 meses de aulas por vez.");
            return dates;
        }
        LocalDate from;
        LocalDate until;
        try {
            from = LocalDate.parse(Objects.requireNonNullElse(body.from(), ""));
            until = LocalDate.parse(Objects.requireNonNullElse(body.until(), ""));
        } catch (DateTimeParseException e) {
            throw new BusinessException("Informe o período (de / até).");
        }
        if (until.isBefore(from)) throw new BusinessException("A data final não pode ser antes da inicial.");
        if (from.plusDays(MAX_LAUNCH_DAYS).isBefore(until))
            throw new BusinessException("Lance no máximo 13 meses de aulas por vez.");
        Set<Integer> days = new HashSet<>();
        for (Integer d : Objects.requireNonNullElse(body.weekDays(), List.<Integer>of()))
            if (d != null && d >= 1 && d <= 7) days.add(d);
        if (days.isEmpty())
            throw new BusinessException(
                    "Marque os dias da semana em que ele dá essas aulas (ou escolha os dias no calendário).");
        for (LocalDate d = from; !d.isAfter(until); d = d.plusDays(1))
            if (days.contains(d.getDayOfWeek().getValue())) dates.add(d);
        if (dates.isEmpty()) throw new BusinessException("Nenhum dos dias da semana marcados cai nesse período.");
        return dates;
    }

    /** the class hour values, checked (messages as the screen shows them) */
    ClassHoursDAO.ClassHourValues validate(ClassHourSaveDTO b, int id) {
        int code = whole(b.code(), "o código", 1, MAX_CODE);
        String description = b.description() == null ? "" : b.description().trim();
        if (description.length() > MAX_DESCRIPTION) description = description.substring(0, MAX_DESCRIPTION);
        if (description.isEmpty()) throw new BusinessException("Informe a descrição (ex.: 1ª aula da manhã).");
        if (classHours.otherWithCode(code, id))
            throw new BusinessException("Já existe outra hora-aula com o código " + code + ".");
        int start = minutes(b.start(), "o início da aula");
        int end = minutes(b.end(), "o fim da aula");
        if (end <= start) throw new BusinessException("O fim da aula precisa ser depois do início.");
        int worth = whole(b.minutes(), "quanto a aula vale em minutos", 1, MAX_MINUTES);
        boolean bonus = Boolean.TRUE.equals(b.bonus());
        BigDecimal factor = bonus ? Objects.requireNonNullElse(b.bonusFactor(), BigDecimal.ONE) : BigDecimal.ZERO;
        if (bonus && (factor.signum() <= 0 || factor.compareTo(MAX_BONUS_FACTOR) > 0))
            throw new BusinessException("Informe o fator do prêmio (ex.: 1,00).");
        return new ClassHoursDAO.ClassHourValues(
                code,
                description,
                Boolean.TRUE.equals(b.deductsLateness()),
                Boolean.TRUE.equals(b.singleLateness()),
                bonus,
                factor,
                start,
                end,
                worth,
                optional(b.lateTolerance(), "a tolerância de atraso (min)", MAX_MINUTES),
                optional(b.earlyLeaveTolerance(), "a tolerância de saída (min)", MAX_MINUTES),
                optional(b.minimumPresence(), "o % mínimo de presença", 100),
                event(b.givenEventId(), "aula dada"),
                event(b.notGivenEventId(), "aula não dada"),
                event(b.absenceEventId(), "falta na aula"),
                bonus ? event(b.bonusEventId(), "prêmio") : null);
    }

    private Integer event(Integer id, String caption) {
        if (id == null) throw new BusinessException("Escolha o evento de " + caption + ".");
        if (!classHours.eventExists(id)) throw new BusinessException("Evento de " + caption + " não encontrado.");
        return id;
    }

    static int minutes(String value, String caption) {
        Matcher m = TIME.matcher(value == null ? "" : value.trim());
        if (!m.find()) throw new BusinessException("Informe " + caption + " (HH:MM).");
        return Integer.parseInt(m.group(1)) * 60 + Integer.parseInt(m.group(2));
    }

    static String hhmm(Integer minute) {
        int m = minute == null ? 0 : minute;
        return String.format("%02d:%02d", m / 60, m % 60);
    }

    private static int whole(Integer v, String caption, int min, int max) {
        if (v == null || v < min || v > max)
            throw new BusinessException("Informe " + caption + " (" + min + " a " + max + ").");
        return v;
    }

    /** optional field: empty = 0 */
    private static int optional(Integer v, String caption, int max) {
        return v == null ? 0 : whole(v, caption, 0, max);
    }

    private static List<Integer> distinct(List<Integer> ids) {
        Set<Integer> out = new LinkedHashSet<>();
        for (Integer x : Objects.requireNonNullElse(ids, List.<Integer>of())) if (x != null) out.add(x);
        return new ArrayList<>(out);
    }

    private static ClassHourDTO toDTO(ClassHoursDAO.ClassHourRow r) {
        return new ClassHourDTO(
                r.id(),
                r.code(),
                r.description(),
                hhmm(r.startMinute()),
                hhmm(r.endMinute()),
                r.minutes(),
                r.lateTolerance(),
                r.earlyLeaveTolerance(),
                r.minimumPresence(),
                r.deductsLateness(),
                r.singleLateness(),
                r.bonus(),
                r.bonusFactor(),
                r.givenEventId(),
                r.notGivenEventId(),
                r.absenceEventId(),
                r.bonusEventId(),
                r.teacherCount());
    }
}
