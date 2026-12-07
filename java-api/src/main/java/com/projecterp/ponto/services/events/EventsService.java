package com.projecterp.ponto.services.events;

import com.projecterp.ponto.dao.events.EventsDAO;
import com.projecterp.ponto.dtos.events.EventDetailDTO;
import com.projecterp.ponto.dtos.events.EventItemDTO;
import com.projecterp.ponto.dtos.events.EventListDTO;
import com.projecterp.ponto.dtos.events.EventNatureDTO;
import com.projecterp.ponto.dtos.events.EventResultDTO;
import com.projecterp.ponto.dtos.events.EventSaveDTO;
import com.projecterp.ponto.dtos.events.SummaryDTO;
import com.projecterp.ponto.dtos.events.SummarySaveDTO;
import com.projecterp.ponto.enums.EventNature;
import com.projecterp.ponto.enums.InconsistencyKind;
import com.projecterp.ponto.enums.SuggestionKind;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.EventKinds;
import com.projecterp.ponto.utils.TextUtils;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Registrations -> Events: the events (with their nature and the summary/payroll event they go to) and the
 * summary/payroll events themselves. Business rules only; the DAO does the database.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EventsService {
    static final BigDecimal MAX_FACTOR = BigDecimal.valueOf(99);
    static final int MAX_DESCRIPTION = 100;
    static final int MAX_SUMMARY_DESCRIPTION = 60;
    static final int MAX_MIRROR_TEXT = 30;

    private final EventsDAO events;

    /** the natures, in the screen order */
    public static List<EventNatureDTO> natures() {
        return Arrays.stream(EventNature.values())
                .map(n -> new EventNatureDTO(n.name(), n.label(), n.sign()))
                .toList();
    }

    @Transactional(readOnly = true)
    public EventListDTO list() {
        List<EventItemDTO> items = events.list().stream()
                .map(r -> {
                    EventNature n = EventNature.fromCode(r.category());
                    return new EventItemDTO(
                            r.id(),
                            r.code(),
                            r.description(),
                            r.factor(),
                            r.category(),
                            n == null ? null : n.sign(),
                            r.summaryCode(),
                            r.summary(),
                            r.payroll(),
                            r.generatesSummary());
                })
                .toList();
        return new EventListDTO(natures(), items);
    }

    @Transactional(readOnly = true)
    public EventDetailDTO get(int id) {
        EventsDAO.EventDetailRow e = events.find(id);
        if (e == null) throw new NotFoundException("Evento não encontrado.");
        return new EventDetailDTO(
                e.id(),
                e.code(),
                e.description(),
                e.factor(),
                Boolean.TRUE.equals(e.hourlyDsr()),
                Boolean.TRUE.equals(e.monthlyDsr()),
                Boolean.TRUE.equals(e.internDsr()),
                Boolean.TRUE.equals(e.teacherDsr()),
                Boolean.TRUE.equals(e.mirror()),
                Objects.requireNonNullElse(e.mirrorText(), ""),
                Boolean.TRUE.equals(e.web()),
                Boolean.TRUE.equals(e.monetary()),
                Boolean.TRUE.equals(e.medicalCertificate()),
                Objects.requireNonNullElse(events.categoryOf(id), ""),
                events.summaryOf(id),
                SuggestionKind.resolve(e.suggestionKind(), e.description()),
                InconsistencyKind.resolve(e.inconsistencyKind(), e.description()));
    }

    @Transactional(readOnly = true)
    public List<SummaryDTO> summaries() {
        return events.summaries().stream()
                .map(r -> new SummaryDTO(r.id(), r.code(), r.description(), r.generatesSummary(), r.payroll()))
                .toList();
    }

    /** creates (no id) or saves (id) a summary/payroll event */
    @Transactional
    public EventResultDTO saveSummary(SummarySaveDTO b) {
        Integer code = b.code();
        String description = TextUtils.trimTo(b.description(), MAX_SUMMARY_DESCRIPTION);
        if (code == null || code < 1) throw new BusinessException("Informe o código do evento de resumo/folha.");
        if (description.isEmpty()) throw new BusinessException("Informe a descrição do evento de resumo/folha.");
        int id = b.id() == null ? 0 : b.id();
        if (events.summaryWithCode(code, id))
            throw new BusinessException("Já existe um evento de resumo com o código " + code + ".");
        boolean generates = Boolean.TRUE.equals(b.generatesSummary());
        boolean payroll = Boolean.TRUE.equals(b.payroll());
        if (id != 0) events.updateSummary(id, code, description, generates, payroll);
        else id = events.insertSummary(code, description, generates, payroll);
        return new EventResultDTO(id, "Evento de resumo/folha salvo.");
    }

    @Transactional
    public EventResultDTO create(EventSaveDTO body) {
        int id = save(body, 0);
        return new EventResultDTO(id, "Evento cadastrado com sucesso.");
    }

    @Transactional
    public EventResultDTO update(int id, EventSaveDTO body) {
        if (!events.exists(id)) throw new NotFoundException("Evento não encontrado.");
        save(body, id);
        return new EventResultDTO(id, "Evento atualizado com sucesso.");
    }

    /** refused while a parameter or an overtime table uses the event; the event is only marked as deleted */
    @Transactional
    public EventResultDTO delete(int id) {
        Integer parameter = events.parameterUsing(id);
        if (parameter != null)
            throw new BusinessException(
                    "Evento usado no parâmetro " + parameter + ". Troque o evento no parâmetro antes de excluir.");
        if (events.overtimeTableUsing(id))
            throw new BusinessException("Evento usado em tabela de hora extra. Remova-o da tabela antes de excluir.");
        events.markDeleted(id);
        return new EventResultDTO(null, "Evento excluído. Os valores já calculados continuam no histórico.");
    }

    /* ---------------- steps ---------------- */
    private int save(EventSaveDTO b, int id) {
        EventsDAO.EventValues values = validate(b);
        String category = blankToNull(b.category());
        if (events.otherWithCode(values.code(), id))
            throw new BusinessException("Já existe outro evento com o código " + values.code() + ".");
        int saved = id;
        // the categories before the update: they are the event's, whatever its new description says
        Kinds kinds = kinds(b, id == 0 ? null : events.find(id), values.description());
        if (id != 0) events.update(id, values);
        else saved = events.insert(values);
        if (kinds != null) events.saveKinds(saved, kinds.suggestion(), kinds.inconsistency());
        events.replaceCategory(saved, category);
        linkSummary(saved, b.summaryId());
        return saved;
    }

    /** the categories of an event (event_kinds): suggestion_kind and inconsistency_kind */
    record Kinds(String suggestion, String inconsistency) {}

    /**
     * the categories to write in event_kinds (suggestion, inconsistency), or null when nothing changes. Each one is the
     * sent value, else the stored one, else the classification of the description the event had until now (new event:
     * its description, so "Atraso" works as always). An update without them keeps the stored ones; an event that had
     * none stored (created by a path that does not classify, e.g. the Saturno) gets them pinned from its current
     * description, so a rename never reclassifies it.
     */
    static Kinds kinds(EventSaveDTO b, EventsDAO.EventDetailRow current, String newDescription) {
        boolean sent = b.suggestionKind() != null || b.inconsistencyKind() != null;
        boolean stored = current != null && current.suggestionKind() != null && current.inconsistencyKind() != null;
        if (!sent && stored) return null;
        String description = current == null ? newDescription : current.description();
        String suggestion = b.suggestionKind() != null
                ? b.suggestionKind().value()
                : EventKinds.suggestion(current == null ? null : current.suggestionKind(), description);
        String inconsistency = b.inconsistencyKind() != null
                ? b.inconsistencyKind().value()
                : EventKinds.inconsistency(current == null ? null : current.inconsistencyKind(), description);
        return new Kinds(suggestion, inconsistency);
    }

    /** the summary/payroll event: changed only when it is not the current one */
    private void linkSummary(int id, Integer summaryId) {
        if (Objects.equals(summaryId, events.summaryOf(id))) return;
        events.deleteSummaryLink(id);
        if (summaryId == null) return;
        if (!events.activeSummary(summaryId)) throw new BusinessException("Evento de resumo/folha não encontrado.");
        events.insertSummaryLink(summaryId, id);
    }

    static EventsDAO.EventValues validate(EventSaveDTO b) {
        Integer code = b.code();
        if (code == null || code < 1) throw new BusinessException("Informe o código do evento.");
        String description = TextUtils.trimTo(b.description(), MAX_DESCRIPTION);
        if (description.isEmpty()) throw new BusinessException("Informe a descrição do evento.");
        BigDecimal factor = Objects.requireNonNullElse(b.factor(), BigDecimal.ZERO);
        if (factor.signum() < 0 || factor.compareTo(MAX_FACTOR) > 0)
            throw new BusinessException("Fator inválido (ex.: 1,60 para hora extra 60%).");
        String category = blankToNull(b.category());
        if (category != null && EventNature.fromCode(category) == null)
            throw new BusinessException("Natureza inválida.");
        boolean mirror = Boolean.TRUE.equals(b.mirror());
        String mirrorText = Objects.requireNonNullElse(b.mirrorText(), "");
        if (mirror && mirrorText.isBlank())
            throw new BusinessException("Informe o texto que aparece no espelho (ou desmarque a opção).");
        return new EventsDAO.EventValues(
                description,
                code,
                factor,
                Boolean.TRUE.equals(b.hourlyDsr()),
                Boolean.TRUE.equals(b.monthlyDsr()),
                Boolean.TRUE.equals(b.internDsr()),
                Boolean.TRUE.equals(b.teacherDsr()),
                mirror,
                mirrorText.length() > MAX_MIRROR_TEXT ? mirrorText.substring(0, MAX_MIRROR_TEXT) : mirrorText,
                Boolean.TRUE.equals(b.web()),
                Boolean.TRUE.equals(b.monetary()),
                Boolean.TRUE.equals(b.medicalCertificate()));
    }

    private static String blankToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
