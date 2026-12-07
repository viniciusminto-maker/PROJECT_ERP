package com.projecterp.ponto.services.calendars;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.calendars.CalendarsDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dtos.calendars.CalendarDTO;
import com.projecterp.ponto.dtos.calendars.CalendarSaveDTO;
import com.projecterp.ponto.dtos.calendars.HolidayInputDTO;
import com.projecterp.ponto.dtos.common.CityDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.HolidayRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The calendar rules of the legacy CalendarsService, now without HTTP and without SQL (DAOs mocked). */
class CalendarsServiceTest {
    private final CalendarsDAO dao = mock(CalendarsDAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final HolidaysService holidays = mock(HolidaysService.class);
    private final CalendarsService service = new CalendarsService(dao, audit, holidays);
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 1L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");

    private static HolidayInputDTO h(String date, String description, boolean yearly) {
        return new HolidayInputDTO(date, description, yearly, false);
    }

    @Test
    void validationKeepsTheLegacyRules() {
        var out = CalendarsService.validate(List.of(
                h("2026-12-25", "natal", true),
                h("2027-12-25", "Natal de novo", true), // same day, yearly: ignored
                h("2026-04-03", "Sexta-feira Santa", false),
                h("2026-04-03", "Sexta-feira Santa", false))); // repeated: ignored
        assertEquals(2, out.size());
        assertEquals(LocalDate.of(2000, 12, 25), out.get(0).date());
        assertEquals("NATAL", out.get(0).description());
        assertEquals(LocalDate.of(2026, 4, 3), out.get(1).date());
    }

    @Test
    void validationMessagesCarryTheLine() {
        var e = assertThrows(
                BusinessException.class,
                () -> CalendarsService.validate(
                        List.of(h("2026-01-01", "ANO NOVO", true), h("2026-13-01", "X", false))));
        assertEquals("Linha 2: data inválida.", e.getMessage());
        e = assertThrows(
                BusinessException.class, () -> CalendarsService.validate(List.of(h("2026-01-01", " ", false))));
        assertEquals("Linha 1: informe a descrição do feriado.", e.getMessage());
        e = assertThrows(
                BusinessException.class, () -> CalendarsService.validate(List.of(h("2026-02-16", "Carnaval", true))));
        assertTrue(e.getMessage().contains("é feriado móvel"));
    }

    @Test
    void citiesNeedTwoLettersAndIgnoreAccents() {
        when(dao.cities()).thenReturn(List.of(new CityDTO(1, "São Paulo", "SP"), new CityDTO(2, "Monte Alto", "SP")));
        assertTrue(service.cities("s").isEmpty());
        assertEquals(List.of(1), service.cities("sao").stream().map(CityDTO::id).toList());
    }

    @Test
    void suggestionsWithoutCacheUseTheSystemListAndTheCityBase() {
        when(holidays.apiSuggestions(anyList(), eq("SP"))).thenReturn(List.of());
        when(dao.city(7)).thenReturn(new CityDTO(7, "MONTE ALTO", " sp"));
        when(dao.baseHolidays("SP", "MONTE ALTO"))
                .thenReturn(List.of(
                        new CalendarsDAO.BaseHolidayRow("E", "07-09", "REV. CONSTITUC. 1932"),
                        new CalendarsDAO.BaseHolidayRow("M", "12-25", "NATAL DA CIDADE"), // national day: skipped
                        new CalendarsDAO.BaseHolidayRow("M", "08-06", "SENHOR BOM JESUS")));
        var s = service.suggestions(7, false);
        assertEquals("SP", s.city().state());
        assertEquals(3, s.years().size());
        var items = s.items();
        assertTrue(items.stream()
                .anyMatch(x -> x.date().equals("2000-12-25") && x.source().equals("Nacional")));
        assertTrue(items.stream().noneMatch(x -> x.description().startsWith("CARNAVAL")));
        assertTrue(items.stream().anyMatch(x -> x.source().equals("Estadual (SP)")));
        assertTrue(items.stream().anyMatch(x -> x.source().equals("Municipal (MONTE ALTO)")));
        assertFalse(items.stream().anyMatch(x -> x.description().equals("NATAL DA CIDADE")));
        assertNull(items.get(0).optional());
    }

    @Test
    void unknownCityIsABusinessError() {
        when(dao.city(9)).thenReturn(null);
        assertEquals(
                "Escolha a cidade.",
                assertThrows(BusinessException.class, () -> service.suggestions(9, true))
                        .getMessage());
    }

    @Test
    void detailOrdersYearlyFirstAndMarksMovable() {
        when(dao.find(3)).thenReturn(new CalendarDTO(3, 10, "MONTE ALTO - SP"));
        when(dao.holidaysOf(3))
                .thenReturn(List.of(
                        new CalendarsDAO.HolidayRow(LocalDateTime.of(2026, 4, 3, 0, 0), "N", "F", "SEXTA-FEIRA SANTA"),
                        new CalendarsDAO.HolidayRow(LocalDateTime.of(2000, 12, 25, 0, 0), "S", "F", "NATAL"),
                        new CalendarsDAO.HolidayRow(LocalDateTime.of(2000, 1, 1, 0, 0), "S", "F", "ANO NOVO")));
        var d = service.getById(3);
        assertEquals(
                List.of("2000-01-01", "2000-12-25", "2026-04-03"),
                d.holidays().stream().map(x -> x.date()).toList());
        assertTrue(d.holidays().get(2).movable());
        when(dao.find(4)).thenReturn(null);
        assertThrows(NotFoundException.class, () -> service.getById(4));
    }

    @Test
    void createSavesHolidaysAndTheMunicipalBase() {
        when(dao.nextCode()).thenReturn(11);
        when(dao.insert("MONTE ALTO - SP", 11)).thenReturn(40);
        when(dao.city(7)).thenReturn(new CityDTO(7, "MONTE ALTO", "SP"));
        when(dao.saveMunicipal(any(), any(), any(), any(), any())).thenReturn(1);
        var body = new CalendarSaveDTO(
                " monte alto - sp ",
                List.of(
                        new HolidayInputDTO("2026-08-06", "Senhor Bom Jesus", true, true),
                        new HolidayInputDTO("2026-07-09", "Rev. Constitucionalista", true, true), // SP state day
                        new HolidayInputDTO("2026-12-25", "Natal", true, false)),
                7);
        var r = service.create(body, WHO);
        assertEquals(40, r.id());
        assertEquals(11, r.code());
        assertEquals(1, r.municipalHolidaysSaved());
        assertEquals(
                "Calendário criado com 3 feriado(s). 1 feriado(s) municipal(is) guardado(s) na base da cidade.",
                r.message());
        verify(dao).deleteHolidays(40);
        verify(dao).saveMunicipal("SP", "MONTE ALTO", "MONTE ALTO", "08-06", "SENHOR BOM JESUS");
    }

    @Test
    void createNeedsAName() {
        var e = assertThrows(BusinessException.class, () -> service.create(new CalendarSaveDTO("  ", null, null), WHO));
        assertEquals("Informe o nome do calendário (ex.: MONTE ALTO - SP).", e.getMessage());
        verify(dao, never()).insert(any(), anyInt());
    }

    @Test
    void updateAuditsAndAnswersNotFound() {
        when(dao.exists(5)).thenReturn(true);
        when(dao.find(5)).thenReturn(new CalendarDTO(5, 2, "X"));
        var r = service.update(5, new CalendarSaveDTO("x", List.of(h("2026-01-01", "Ano novo", true)), null), WHO);
        assertEquals("Calendário salvo com 1 feriado(s). Recalcule os períodos abertos para aplicar.", r.message());
        verify(audit).log(WHO, "U", "HS_TB_01131", "CALENDARIO X: 1 FERIADO(S)");
        when(dao.exists(6)).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.update(6, new CalendarSaveDTO("x", null, null), WHO));
    }

    @Test
    void holidayRules() {
        assertEquals(LocalDate.of(2026, 4, 5), HolidayRules.easter(2026));
        assertEquals("ANIV. DE SÃO PAULO", HolidayRules.abbreviate("aniversário de são paulo"));
        assertEquals("EMANCIP. DE SERGIPE", HolidayRules.abbreviate("Emancipação Política de Sergipe"));
        assertEquals(21, HolidayRules.abbreviate("N".repeat(40)).length());
        assertEquals("SAO PAULO", HolidayRules.normalize("  são  paulo "));
        assertTrue(HolidayRules.isMovable("Paixão de Cristo"));
        assertFalse(DateUtils.isIsoDate("2026-02-30"));
    }
}
