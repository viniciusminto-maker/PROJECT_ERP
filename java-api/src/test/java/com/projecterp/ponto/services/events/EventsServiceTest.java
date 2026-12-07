package com.projecterp.ponto.services.events;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.events.EventsDAO;
import com.projecterp.ponto.dtos.events.EventSaveDTO;
import com.projecterp.ponto.dtos.events.SummarySaveDTO;
import com.projecterp.ponto.enums.InconsistencyKind;
import com.projecterp.ponto.enums.SuggestionKind;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** The event rules of the legacy EventsService, now without HTTP and without SQL (DAO mocked). */
class EventsServiceTest {
    private final EventsDAO dao = mock(EventsDAO.class);
    private final EventsService service = new EventsService(dao);

    private static EventSaveDTO event(
            Integer code, String category, BigDecimal factor, Boolean mirror, Integer summary) {
        return event(code, "HORA EXTRA 60%", category, factor, mirror, summary, null, null);
    }

    private static EventSaveDTO event(
            Integer code,
            String description,
            String category,
            BigDecimal factor,
            Boolean mirror,
            Integer summary,
            SuggestionKind suggestion,
            InconsistencyKind inconsistency) {
        return new EventSaveDTO(
                code,
                description,
                factor,
                category,
                true,
                false,
                false,
                false,
                mirror,
                "",
                false,
                false,
                false,
                summary,
                suggestion,
                inconsistency);
    }

    @Test
    void legacyValidationMessages() {
        assertEquals(
                "Informe o código do evento.",
                assertThrows(BusinessException.class, () -> EventsService.validate(event(0, null, null, false, null)))
                        .getMessage());
        assertEquals(
                "Fator inválido (ex.: 1,60 para hora extra 60%).",
                assertThrows(
                                BusinessException.class,
                                () -> EventsService.validate(event(1, null, BigDecimal.valueOf(100), false, null)))
                        .getMessage());
        assertEquals(
                "Natureza inválida.",
                assertThrows(BusinessException.class, () -> EventsService.validate(event(1, "XX", null, false, null)))
                        .getMessage());
        assertEquals(
                "Informe o texto que aparece no espelho (ou desmarque a opção).",
                assertThrows(BusinessException.class, () -> EventsService.validate(event(1, "DE", null, true, null)))
                        .getMessage());
        assertEquals(
                BigDecimal.ZERO,
                EventsService.validate(event(1, "", null, false, null)).factor());
    }

    @Test
    void createWritesNatureAndSummaryLink() {
        when(dao.insert(any())).thenReturn(42);
        when(dao.activeSummary(7)).thenReturn(true);
        var r = service.create(event(500, "DE", BigDecimal.valueOf(1.6), false, 7));
        assertEquals(42, r.id());
        verify(dao).replaceCategory(42, "DE");
        verify(dao).insertSummaryLink(7, 42);
    }

    private static EventsDAO.EventDetailRow stored(String description, String suggestion, String inconsistency) {
        return new EventsDAO.EventDetailRow(
                5,
                600,
                description,
                null,
                false,
                false,
                false,
                false,
                false,
                "",
                false,
                false,
                false,
                suggestion,
                inconsistency);
    }

    @Test
    void createWithoutKindsClassifiesTheDescription() {
        when(dao.insert(any())).thenReturn(42);
        service.create(event(600, "Atraso", "FA", null, false, null, null, null));
        verify(dao).saveKinds(42, "absence", "late");
        when(dao.insert(any())).thenReturn(43);
        service.create(event(601, "Adicional", null, null, false, null, null, null));
        verify(dao).saveKinds(43, "none", "none");
    }

    @Test
    void createWithKindsKeepsTheChosenOnes() {
        when(dao.insert(any())).thenReturn(42);
        service.create(event(600, "Atraso", null, null, false, null, SuggestionKind.NONE, null));
        verify(dao).saveKinds(42, "none", "late"); // the one not sent comes from the description
    }

    @Test
    void updateWithoutKindsKeepsTheStoredOnesAfterARename() {
        when(dao.exists(5)).thenReturn(true);
        when(dao.find(5)).thenReturn(stored("Atraso", "absence", "late"));
        service.update(5, event(600, "Bônus", null, null, false, null, null, null));
        verify(dao).update(eq(5), any());
        verify(dao, never()).saveKinds(anyInt(), any(), any()); // nothing sent: the stored row stays
    }

    @Test
    void updateWithKindsReplacesOnlyTheSentOnes() {
        when(dao.exists(5)).thenReturn(true);
        when(dao.find(5)).thenReturn(stored("Atraso", "absence", "late"));
        service.update(5, event(600, "Atraso", null, null, false, null, SuggestionKind.BANK, null));
        verify(dao).saveKinds(5, "bank", "late");
    }

    @Test
    void updateOfAnEventWithoutKindsPinsTheOldDescriptionsSoARenameDoesNotReclassify() {
        when(dao.exists(5)).thenReturn(true);
        when(dao.find(5)).thenReturn(stored("Atraso", null, null)); // no event_kinds row (e.g. created by the Saturno)
        service.update(5, event(600, "Bônus", null, null, false, null, null, null));
        verify(dao).saveKinds(5, "absence", "late");
    }

    @Test
    void getReturnsTheStoredKindsOrTheDescriptionsWhenNotStored() {
        when(dao.find(5)).thenReturn(stored("Atrasos", "none", "none"));
        var e = service.get(5);
        assertEquals(SuggestionKind.NONE, e.suggestionKind()); // stored: kept even though the text says "atraso"
        assertEquals(InconsistencyKind.NONE, e.inconsistencyKind());
        when(dao.find(5)).thenReturn(stored("Atrasos", null, null));
        e = service.get(5);
        assertEquals(SuggestionKind.ABSENCE, e.suggestionKind()); // no row: from the description, as before
        assertEquals(InconsistencyKind.LATE, e.inconsistencyKind());
    }

    @Test
    void updateOfMissingEventIs404() {
        when(dao.exists(3)).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.update(3, event(1, null, null, false, null)));
        verify(dao, never()).update(anyInt(), any());
    }

    @Test
    void deleteRefusedWhileAParameterUsesTheEvent() {
        when(dao.parameterUsing(9)).thenReturn(12);
        assertEquals(
                "Evento usado no parâmetro 12. Troque o evento no parâmetro antes de excluir.",
                assertThrows(BusinessException.class, () -> service.delete(9)).getMessage());
        verify(dao, never()).markDeleted(9);
    }

    @Test
    void summaryCodeMustBeUnique() {
        when(dao.summaryWithCode(10, 0)).thenReturn(true);
        assertEquals(
                "Já existe um evento de resumo com o código 10.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveSummary(new SummarySaveDTO(null, 10, "HE", true, true)))
                        .getMessage());
        assertEquals(6, EventsService.natures().size());
    }
}
