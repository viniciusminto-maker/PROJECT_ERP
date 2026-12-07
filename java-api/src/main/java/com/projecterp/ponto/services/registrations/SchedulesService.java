package com.projecterp.ponto.services.registrations;

import static com.projecterp.ponto.services.registrations.RegistrationRules.hhmm;
import static com.projecterp.ponto.services.registrations.RegistrationRules.invalid;
import static com.projecterp.ponto.services.registrations.RegistrationRules.minutes;

import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dao.registrations.SchedulesDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDayDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSaveDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSummaryDTO;
import com.projecterp.ponto.enums.RegistrationType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Work schedules (Registrations -> Schedules): list, detail, create, save and delete (only without active employees).
 * Times travel as "HH:MM" and are stored in minutes; each time has the day of the workday it falls on (1, 2 or 3,
 * stored as 0..2). A working day needs Entrada 01 and Saída 01, the times in order, at most 24 hours and the rollover
 * after the end of the workday. Any combination of days (5x2, 4x3, two compensated days...): the first weekly rest
 * and compensated day (in week order) stay in cd_dsr / cd_compensado, as before; the others go to cd_dsr_extra /
 * cd_compensado_extra, one bit per weekday (null when there are none, as in every schedule made before).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class SchedulesService {
    /** cd_dsr / cd_compensado without a day */
    static final int NO_DAY = 255;

    /** the default rollover (23:59, same day) */
    static final int DEFAULT_ROLLOVER = 1439;

    static final List<String> DAY_NAMES = List.of("Domingo", "Segunda", "Terça", "Quarta", "Quinta", "Sexta", "Sábado");

    /** the field prefixes of the error details, Sunday first */
    static final List<String> DAY_FIELDS = List.of("sun", "mon", "tue", "wed", "thu", "fri", "sat");

    private static final List<String> TIMES = SchedulesDAO.TIME_FIELDS;

    private final SchedulesDAO schedules;
    private final RegistrationLookupsDAO lookups;

    @Transactional(readOnly = true)
    public List<ScheduleSummaryDTO> list() {
        List<ScheduleSummaryDTO> out = new ArrayList<>();
        for (SchedulesDAO.ScheduleRow h : schedules.list()) {
            ScheduleDTO x = toDTO(h);
            List<String> summary = new ArrayList<>();
            for (ScheduleDayDTO d : x.days())
                if ("workday".equals(d.type()))
                    summary.add(d.name().substring(0, 3) + " " + d.start() + "-"
                            + (d.end().isEmpty() ? d.mealStart() : d.end()));
            out.add(new ScheduleSummaryDTO(
                    x.id(),
                    x.code(),
                    x.description(),
                    x.type(),
                    x.weeklyHours(),
                    h.activeEmployees() == null ? 0 : h.activeEmployees(),
                    String.join(" · ", summary.subList(0, Math.min(2, summary.size())))));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public ScheduleDTO getById(int id) {
        SchedulesDAO.ScheduleRow r = schedules.find(id);
        if (r == null) throw new NotFoundException("Horário não encontrado.");
        return toDTO(r);
    }

    @Transactional
    public SaveResultDTO create(ScheduleSaveDTO body, CredentialsDTO who) {
        SchedulesDAO.ScheduleRow row = build(body, true);
        checkCode(row.code(), 0);
        int id = schedules.insert(row);
        log.info("Schedule {} created by {}", id, who.login());
        return new SaveResultDTO(id, "Horário cadastrado com sucesso.");
    }

    /** the internal alternative references the screen does not edit stay as they are */
    @Transactional
    public SaveResultDTO update(int id, ScheduleSaveDTO body) {
        SchedulesDAO.ScheduleRow row = build(body, false);
        checkCode(row.code(), id);
        if (!schedules.update(id, row)) throw new NotFoundException("Horário não encontrado.");
        return new SaveResultDTO(id, "Horário atualizado com sucesso.");
    }

    @Transactional
    public MessageDTO delete(int id) {
        int n = lookups.countActiveEmployees(RegistrationType.SCHEDULE, id);
        if (n != 0)
            throw new BusinessException("Não é possível excluir: " + n
                    + " pessoa(s) ativa(s) usam este horário. Troque o horário delas antes.");
        schedules.markDeleted(id);
        return new MessageDTO("Horário excluído.");
    }

    private void checkCode(int code, int id) {
        if (schedules.codeInUse(code, id)) throw invalid("Já existe outro horário com o código " + code + ".", "code");
    }

    /* ---------------- stored row -> screen ---------------- */

    static String typeOf(SchedulesDAO.ScheduleRow h) {
        return h.byWorkday() ? "workday" : h.compensatesLateness() ? "compensatesLateness" : "british";
    }

    static ScheduleDTO toDTO(SchedulesDAO.ScheduleRow h) {
        List<ScheduleDayDTO> days = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            SchedulesDAO.ScheduleDayRow d = h.days().get(i);
            String type = "workday";
            if (Integer.valueOf(i).equals(h.weeklyRestDay()) || hasDay(h.extraWeeklyRestDays(), i)) type = "weeklyRest";
            else if (Integer.valueOf(i).equals(h.compensatedDay()) || hasDay(h.extraCompensatedDays(), i))
                type = "compensated";
            else if (d.times().get("entrada") == null) type = "free";
            Map<String, String> t = new LinkedHashMap<>();
            Map<String, Integer> day = new LinkedHashMap<>();
            for (String c : TIMES) {
                t.put(c, hhmm(d.times().get(c)));
                Integer ref = d.references().get(c);
                day.put(c, (ref == null ? 0 : ref) + 1); // shown as the day of the workday: 1, 2, 3
            }
            days.add(day(i, type, hhmm(d.worked()), hhmm(d.deducted()), d, t, day));
        }
        return new ScheduleDTO(
                h.id(),
                h.code(),
                h.description() == null ? "" : h.description(),
                typeOf(h),
                hhmm(h.weeklyMinutes()),
                hhmm(h.breakAMinutes()),
                hhmm(h.breakBMinutes()),
                h.singleFlexible(),
                hhmm(h.art71Minutes()),
                days);
    }

    private static ScheduleDayDTO day(
            int i,
            String type,
            String worked,
            String deducted,
            SchedulesDAO.ScheduleDayRow d,
            Map<String, String> t,
            Map<String, Integer> day) {
        return new ScheduleDayDTO(
                i,
                DAY_NAMES.get(i),
                type,
                worked,
                deducted,
                d.flexible(),
                d.breakA(),
                d.breakB(),
                d.art71(),
                t.get("entrada"),
                day.get("entrada"),
                t.get("saidarefeicao"),
                day.get("saidarefeicao"),
                t.get("entradarefeicao"),
                day.get("entradarefeicao"),
                t.get("saida"),
                day.get("saida"),
                t.get("virada"),
                day.get("virada"),
                t.get("flexivel_entrada"),
                day.get("flexivel_entrada"),
                t.get("flexivel_saida"),
                day.get("flexivel_saida"),
                t.get("cafe_a_entrada"),
                day.get("cafe_a_entrada"),
                t.get("cafe_a_saida"),
                day.get("cafe_a_saida"),
                t.get("cafe_b_entrada"),
                day.get("cafe_b_entrada"),
                t.get("cafe_b_saida"),
                day.get("cafe_b_saida"));
    }

    /** the time a day sent for a stored time name */
    static String timeOf(ScheduleDayDTO d, String c) {
        return switch (c) {
            case "entrada" -> d.start();
            case "saidarefeicao" -> d.mealStart();
            case "entradarefeicao" -> d.mealEnd();
            case "saida" -> d.end();
            case "virada" -> d.dayRollover();
            case "flexivel_entrada" -> d.flexibleStart();
            case "flexivel_saida" -> d.flexibleEnd();
            case "cafe_a_entrada" -> d.breakAStart();
            case "cafe_a_saida" -> d.breakAEnd();
            case "cafe_b_entrada" -> d.breakBStart();
            default -> d.breakBEnd();
        };
    }

    /** the day of the workday (1..3) a day sent for a stored time name */
    static Integer workdayDayOf(ScheduleDayDTO d, String c) {
        return switch (c) {
            case "entrada" -> d.startDay();
            case "saidarefeicao" -> d.mealStartDay();
            case "entradarefeicao" -> d.mealEndDay();
            case "saida" -> d.endDay();
            case "virada" -> d.dayRolloverDay();
            case "flexivel_entrada" -> d.flexibleStartDay();
            case "flexivel_saida" -> d.flexibleEndDay();
            case "cafe_a_entrada" -> d.breakAStartDay();
            case "cafe_a_saida" -> d.breakAEndDay();
            case "cafe_b_entrada" -> d.breakBStartDay();
            default -> d.breakBEndDay();
        };
    }

    /** the contract name of a stored time name (error details) */
    static String fieldOf(String c) {
        return switch (c) {
            case "entrada" -> "start";
            case "saidarefeicao" -> "mealStart";
            case "entradarefeicao" -> "mealEnd";
            case "saida" -> "end";
            case "virada" -> "dayRollover";
            case "flexivel_entrada" -> "flexibleStart";
            case "flexivel_saida" -> "flexibleEnd";
            case "cafe_a_entrada" -> "breakAStart";
            case "cafe_a_saida" -> "breakAEnd";
            case "cafe_b_entrada" -> "breakBStart";
            default -> "breakBEnd";
        };
    }

    /* ---------------- screen -> stored row (checks) ---------------- */

    /** the extra days: one bit per weekday (Sunday = bit 0), null when there are none */
    private record Totals(
            int weeklyRestDay,
            Integer extraWeeklyRestDays,
            int compensatedDay,
            Integer extraCompensatedDays,
            int weekly) {}

    /** the weekday is in the bit set of extra days */
    static boolean hasDay(Integer days, int weekday) {
        return days != null && (days >> weekday & 1) == 1;
    }

    /** checks the schedule sent and builds the row to store (newRow: the alternative references are written) */
    static SchedulesDAO.ScheduleRow build(ScheduleSaveDTO b, boolean newRow) {
        Integer code = b.code();
        if (!RegistrationRules.validCode(code))
            throw invalid("Informe o código do horário (número maior que zero).", "code");
        String description = RegistrationRules.text(b.description(), 80);
        if (description == null) throw invalid("Informe o nome do horário.", "description");
        String type = b.type();
        if (!"workday".equals(type) && !"compensatesLateness".equals(type) && !"british".equals(type))
            throw invalid("Escolha o tipo de jornada.", "type");
        if (b.days() == null || b.days().size() != 7) throw invalid("Configuração dos dias incompleta.");
        int breakA = orZero(minutes(b.breakATime(), "Tempo do café A", "breakATime"));
        int breakB = orZero(minutes(b.breakBTime(), "Tempo do café B", "breakBTime"));
        int art71 = orZero(minutes(b.art71Time(), "Tempo do art. 71", "art71Time"));
        List<SchedulesDAO.ScheduleDayRow> days = new ArrayList<>();
        Totals totals = buildDays(b.days(), days, newRow);
        Integer weekly = minutes(b.weeklyHours(), "Jornada semanal", "weeklyHours", false, RegistrationRules.WEEK_MAX);
        return new SchedulesDAO.ScheduleRow(
                null,
                code,
                description,
                type.equals("workday"),
                type.equals("compensatesLateness"),
                totals.weeklyRestDay(),
                totals.extraWeeklyRestDays(),
                totals.compensatedDay(),
                totals.extraCompensatedDays(),
                weekly == null ? totals.weekly() : weekly,
                breakA,
                breakB,
                Boolean.TRUE.equals(b.singleFlexible()),
                art71,
                days,
                null);
    }

    private static Totals buildDays(List<ScheduleDayDTO> input, List<SchedulesDAO.ScheduleDayRow> out, boolean newRow) {
        int weeklyRest = NO_DAY;
        int extraRest = 0;
        int compensated = NO_DAY;
        int extraCompensated = 0;
        int workDays = 0;
        int weekly = 0;
        for (int i = 0; i < 7; i++) {
            ScheduleDayDTO day = input.get(i) == null ? emptyDay() : input.get(i);
            String type = dayType(day.type());
            // the first one (in week order) stays in cd_dsr / cd_compensado, as before; the others are extra days
            if (type.equals("weeklyRest")) {
                if (weeklyRest == NO_DAY) weeklyRest = i;
                else extraRest |= 1 << i;
            }
            if (type.equals("compensated")) {
                if (compensated == NO_DAY) compensated = i;
                else extraCompensated |= 1 << i;
            }
            boolean works = type.equals("workday");
            SchedulesDAO.ScheduleDayRow row = buildDay(i, day, works, newRow);
            if (works) {
                workDays++;
                weekly += row.worked();
            }
            out.add(row);
        }
        if (workDays == 0) throw invalid("O horário precisa ter pelo menos um dia de jornada.");
        return new Totals(
                weeklyRest,
                extraRest == 0 ? null : extraRest,
                compensated,
                extraCompensated == 0 ? null : extraCompensated,
                weekly);
    }

    private static String dayType(String t) {
        return "workday".equals(t) || "weeklyRest".equals(t) || "compensated".equals(t) || "free".equals(t)
                ? t
                : "workday";
    }

    private static ScheduleDayDTO emptyDay() {
        return new ScheduleDayDTO(
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private static SchedulesDAO.ScheduleDayRow buildDay(int i, ScheduleDayDTO day, boolean works, boolean newRow) {
        String name = DAY_NAMES.get(i);
        String d = DAY_FIELDS.get(i);
        Map<String, Integer> times = new LinkedHashMap<>();
        Map<String, Integer> refs = new LinkedHashMap<>();
        for (String c : TIMES) {
            // the rollover counts on every day (ex.: weekly rest after a Saturday night); the others only when working
            boolean uses = works || c.equals("virada");
            times.put(
                    c, uses ? minutes(timeOf(day, c), name + " – " + c.replace('_', ' '), d + "." + fieldOf(c)) : null);
            if (uses) {
                Integer n = workdayDayOf(day, c);
                int dayOfWorkday = n == null ? 1 : n;
                if (dayOfWorkday < 1 || dayOfWorkday > 3)
                    throw invalid(name + ": o dia da marcação deve ser 1, 2 ou 3.", d + "." + fieldOf(c));
                refs.put(c, dayOfWorkday - 1);
            } else refs.put(c, 0);
        }
        int worked = 0;
        int deducted = 0;
        if (works) {
            int[] hours = checkWorkday(name, d, times, refs, day);
            worked = hours[0];
            deducted = hours[1];
        } else defaultRollover(times, refs);
        Integer start = times.get("entrada");
        return new SchedulesDAO.ScheduleDayRow(
                times,
                refs,
                worked,
                deducted,
                works && Boolean.TRUE.equals(day.flexible()),
                works && Boolean.TRUE.equals(day.breakA()),
                works && Boolean.TRUE.equals(day.breakB()),
                works && Boolean.TRUE.equals(day.art71()),
                newRow ? (start == null ? 0 : start) : null);
    }

    private static void defaultRollover(Map<String, Integer> times, Map<String, Integer> refs) {
        if (times.get("virada") == null) {
            times.put("virada", DEFAULT_ROLLOVER);
            refs.put("virada", 0);
        }
    }

    /** the checks of a working day; its worked and deducted minutes */
    private static int[] checkWorkday(
            String name, String d, Map<String, Integer> times, Map<String, Integer> refs, ScheduleDayDTO day) {
        if (times.get("entrada") == null)
            throw invalid(
                    name + ": informe a Entrada 01 ou mude o tipo do dia para DSR, Compensado ou Dia livre.",
                    d + ".start");
        if (times.get("saidarefeicao") == null) throw invalid(name + ": informe a Saída 01.", d + ".mealStart");
        if ((times.get("entradarefeicao") == null) != (times.get("saida") == null))
            throw invalid(
                    name + ": preencha a Entrada 02 e a Saída 02 juntas (ou deixe as duas em branco).",
                    d + ".mealEnd",
                    d + ".end");
        // absolute position in minutes, counting the day of the workday (1, 2, 3)
        List<Integer> seq = new ArrayList<>();
        for (String c : List.of("entrada", "saidarefeicao", "entradarefeicao", "saida"))
            if (times.get(c) != null) seq.add(refs.get(c) * 1440 + times.get(c));
        for (int k = 1; k < seq.size(); k++)
            if (seq.get(k) <= seq.get(k - 1))
                throw invalid(
                        name + ": os horários precisam estar em ordem. Se a jornada termina no dia seguinte, marque"
                                + " o dia 2 na marcação que passa da meia-noite.",
                        d + ".start");
        int worked = seq.get(1) - seq.get(0) + (seq.size() == 4 ? seq.get(3) - seq.get(2) : 0);
        if (worked > 1440) throw invalid(name + ": jornada maior que 24 horas. Confira os horários.", d + ".start");
        Integer desc = minutes(day.deductedHours(), name + " – horas descontadas", d + ".deductedHours");
        defaultRollover(times, refs);
        int end = seq.get(seq.size() - 1);
        int rollover = refs.get("virada") * 1440 + times.get("virada");
        if (rollover < end)
            throw invalid(
                    name + ": a hora de virada (" + hhmm(times.get("virada")) + " dia " + (refs.get("virada") + 1)
                            + ") precisa ser depois do fim da jornada.",
                    d + ".dayRollover");
        if (Boolean.TRUE.equals(day.flexible())
                && (times.get("flexivel_entrada") == null || times.get("flexivel_saida") == null))
            throw invalid(
                    name + ": informe entrada e saída do flexível ou desmarque o flexível.", d + ".flexibleStart");
        return new int[] {worked, desc == null ? worked : desc};
    }

    private static int orZero(Integer v) {
        return v == null ? 0 : v;
    }
}
