package com.projecterp.ponto.services.routines;

import com.projecterp.ponto.dao.routines.AllowanceSchedulesDAO;
import com.projecterp.ponto.dtos.routines.AllowanceScheduleDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Routines -> allowance schedules: the allowance that the engine posts on the chosen dates for the chosen employees
 * (event to allow -> allowance event, total or partial). Saving and deleting go through the Saturno functions; their
 * refusal message is shown as is (422).
 */
@Service
@RequiredArgsConstructor
public class AllowanceSchedulesService {
    static final int DESCRIPTION_MAX = 100;
    static final int MAX_DATES = 1000;
    static final String PARTIAL = "P";
    static final String TOTAL = "T";
    static final Set<String> ACTINGS = Set.of("A", "E", "S");
    static final String DEFAULT_ACTING = "A";

    private final AllowanceSchedulesDAO schedules;
    private final CompanyScopeService scope;

    @Transactional(readOnly = true)
    public AllowanceScheduleDTO.ListResult list() {
        List<AllowanceScheduleDTO.Summary> items = schedules.list().stream()
                .map(r -> new AllowanceScheduleDTO.Summary(
                        r.id(),
                        r.code(),
                        r.description(),
                        r.type(),
                        r.value(),
                        r.origin(),
                        r.destination(),
                        r.justification(),
                        r.dateCount(),
                        r.firstDate(),
                        r.lastDate(),
                        r.employeeCount()))
                .toList();
        int next = items.stream()
                        .map(AllowanceScheduleDTO.Summary::code)
                        .filter(Objects::nonNull)
                        .mapToInt(c -> Math.max(c, 0))
                        .max()
                        .orElse(0)
                + 1;
        return new AllowanceScheduleDTO.ListResult(items, next);
    }

    @Transactional(readOnly = true)
    public AllowanceScheduleDTO.Detail find(int id) {
        AllowanceSchedulesDAO.DetailRow a = schedules.find(id);
        if (a == null) throw new NotFoundException("Programação não encontrada.");
        return new AllowanceScheduleDTO.Detail(
                new AllowanceScheduleDTO.Schedule(
                        a.id(),
                        a.code(),
                        a.description(),
                        a.acting(),
                        a.type(),
                        a.value(),
                        a.minimum(),
                        a.maximum(),
                        a.originEventId(),
                        a.destinationEventId(),
                        a.justificationId()),
                schedules.dates(id),
                schedules.employees(id).stream()
                        .map(e -> new AllowanceScheduleDTO.Employee(e.id(), e.name(), e.badge(), e.companyId()))
                        .toList());
    }

    @Transactional
    public AllowanceScheduleDTO.SaveResult save(AllowanceScheduleDTO.SaveRequest b, CredentialsDTO who) {
        scope.checkPersons(who, b.employeeIds());
        AllowanceSchedulesDAO.Values values = validate(b, who);
        AllowanceScheduleDTO.Previous before =
                values.id() != 0 ? previous(values.id()) : new AllowanceScheduleDTO.Previous(List.of(), List.of());
        AllowanceSchedulesDAO.FunctionResult r = schedules.save(values);
        if (!r.ok()) throw new BusinessException(r.message() != null ? r.message() : "Não foi possível salvar.");
        return new AllowanceScheduleDTO.SaveResult(r.id(), "Programação de abono salva.", before);
    }

    @Transactional
    public AllowanceScheduleDTO.SaveResult delete(int id) {
        AllowanceScheduleDTO.Previous before = previous(id);
        AllowanceSchedulesDAO.FunctionResult r = schedules.delete(id);
        if (!r.ok()) throw new BusinessException(r.message() != null ? r.message() : "Não foi possível excluir.");
        return new AllowanceScheduleDTO.SaveResult(null, "Programação excluída.", before);
    }

    /* ------------------------------------------------------------------ steps */

    /** the same checks and messages as before; returns the values with the XML of employees and dates */
    private AllowanceSchedulesDAO.Values validate(AllowanceScheduleDTO.SaveRequest b, CredentialsDTO who) {
        int id = whole(b.id(), "Id", 0, false);
        int code = whole(b.code(), "Código", 1, true);
        String description = b.description() == null ? "" : b.description().strip();
        if (description.length() > DESCRIPTION_MAX) description = description.substring(0, DESCRIPTION_MAX);
        if (description.isEmpty()) throw new BusinessException("Informe a descrição.");
        int origin = whole(b.originEventId(), "Evento a abonar", 1, true);
        int destination = whole(b.destinationEventId(), "Evento de abono", 1, true);
        int justification = whole(b.justificationId(), "Justificativa", 0, false);
        String type = PARTIAL.equals(b.type()) ? PARTIAL : TOTAL;
        String acting = ACTINGS.contains(b.acting()) ? b.acting() : DEFAULT_ACTING;
        int value = type.equals(PARTIAL) ? whole(b.value(), "Horas a abonar", 1, true) : 0;
        int minimum = whole(b.minimum(), "Mínimo", 0, false);
        int maximum = whole(b.maximum(), "Máximo", 0, false);
        if (maximum != 0 && maximum < minimum) throw new BusinessException("O máximo não pode ser menor que o mínimo.");
        List<LocalDate> dates = new ArrayList<>(new TreeSet<>(RoutinesTexts.validDates(b.dates())));
        if (dates.isEmpty()) throw new BusinessException("Inclua pelo menos uma data.");
        if (dates.size() > MAX_DATES) throw new BusinessException("Máximo de 1000 datas por programação.");
        List<Integer> employees = b.employeeIds() == null
                ? List.of()
                : new ArrayList<>(new LinkedHashSet<>(
                        b.employeeIds().stream().filter(Objects::nonNull).toList()));
        if (employees.isEmpty()) throw new BusinessException("Escolha pelo menos um colaborador.");
        if (schedules.countInScope(employees, who.companyIds()) != employees.size())
            throw new BusinessException("Há colaborador fora do seu acesso.");
        StringBuilder xmlEmployees = new StringBuilder(), xmlDates = new StringBuilder();
        for (Integer pk : employees)
            xmlEmployees.append("<FUNCIONARIO><ID>").append(pk).append("</ID></FUNCIONARIO>");
        for (LocalDate d : dates) xmlDates.append("<DATA><VALOR>").append(d).append("</VALOR></DATA>");
        return new AllowanceSchedulesDAO.Values(
                id,
                code,
                description,
                acting,
                type,
                value,
                minimum,
                maximum,
                origin,
                destination,
                justification != 0 ? justification : null,
                xmlEmployees.toString(),
                xmlDates.toString());
    }

    private AllowanceScheduleDTO.Previous previous(int id) {
        return new AllowanceScheduleDTO.Previous(schedules.dates(id), schedules.employeeIds(id));
    }

    /** a whole number at least min; missing = 0 when optional ("X inválido." otherwise) */
    private static int whole(Integer v, String label, int min, boolean required) {
        if (v == null) {
            if (!required) return 0;
            throw new BusinessException(label + " inválido.");
        }
        if (v < min) throw new BusinessException(label + " inválido.");
        return v;
    }
}
