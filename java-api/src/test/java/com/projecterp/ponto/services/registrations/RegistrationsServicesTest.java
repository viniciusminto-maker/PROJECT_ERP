package com.projecterp.ponto.services.registrations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.registrations.CompaniesDAO;
import com.projecterp.ponto.dao.registrations.OvertimeTablesDAO;
import com.projecterp.ponto.dao.registrations.RegistrationEventsDAO;
import com.projecterp.ponto.dao.registrations.RegistrationLookupsDAO;
import com.projecterp.ponto.dao.registrations.SchedulesDAO;
import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dtos.registrations.CompanySaveDTO;
import com.projecterp.ponto.dtos.registrations.EventRefDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeBandDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeDayDTO;
import com.projecterp.ponto.dtos.registrations.OvertimeTableDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleDayDTO;
import com.projecterp.ponto.dtos.registrations.ScheduleSaveDTO;
import com.projecterp.ponto.enums.RegistrationType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The registrations rules of the legacy RegistrationsService, now without HTTP and without SQL (DAOs mocked). */
class RegistrationsServicesTest {
    private static final CredentialsDTO ALL = who(null);
    private static final CredentialsDTO ONLY_7 = who(List.of(7));

    private static CredentialsDTO who(List<Integer> companies) {
        return new CredentialsDTO(
                1L,
                1L,
                "rh",
                "acme",
                "project_erp_new",
                companies,
                false,
                false,
                null,
                Set.of(),
                Set.of(),
                "10.0.0.1");
    }

    private final CompaniesDAO companies = mock(CompaniesDAO.class);
    private final RegistrationLookupsDAO lookups = mock(RegistrationLookupsDAO.class);
    private final RegistrationEventsDAO events = mock(RegistrationEventsDAO.class);
    private final SchedulesDAO schedules = mock(SchedulesDAO.class);
    private final OvertimeTablesDAO tables = mock(OvertimeTablesDAO.class);
    private final CompanyScopeService scope = new CompanyScopeService(mock(CompanyScopeDAO.class));
    private final CompaniesService companiesService = new CompaniesService(companies, lookups, scope);
    private final SchedulesService schedulesService = new SchedulesService(schedules, lookups);
    private final OvertimeTablesService overtime = new OvertimeTablesService(tables, events);

    /* ---------------- shared rules ---------------- */

    @Test
    void timesAndCnpj() {
        assertEquals(480, RegistrationRules.minutes("08:00", "Entrada", "start"));
        assertEquals(480, RegistrationRules.minutes("480", "Entrada", "start"));
        assertNull(RegistrationRules.minutes(" __:__ ", "Entrada", "start"));
        var e = assertThrows(BusinessException.class, () -> RegistrationRules.minutes("8h", "Entrada", "start"));
        assertEquals("Entrada: use o formato HH:MM (ex.: 08:00).", e.getMessage());
        assertEquals(Map.of("fields", List.of("start")), e.getDetails());
        e = assertThrows(BusinessException.class, () -> RegistrationRules.minutes("24:00", "Entrada", "start"));
        assertEquals("Entrada: valor acima do permitido.", e.getMessage());
        assertEquals("99999:59", RegistrationRules.hhmm(RegistrationRules.HOUR_BANK_MAX));
        assertEquals("", RegistrationRules.hhmm(null));
        assertTrue(RegistrationRules.isValidCnpj("11.222.333/0001-81"));
        assertTrue(RegistrationRules.isValidCnpj("12.ABC.345/01DE-35")); // alphanumeric (RFB example)
        assertFalse(RegistrationRules.isValidCnpj("11.222.333/0001-82"));
        assertFalse(RegistrationRules.isValidCnpj("11111111111111"));
    }

    /* ---------------- companies ---------------- */

    private static CompanySaveDTO company(Integer code, String type, String document) {
        return new CompanySaveDTO(
                code,
                "EMPRESA X",
                null,
                type,
                document,
                null,
                null,
                null,
                null,
                "15910-000",
                "RUA A",
                "10",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null);
    }

    @Test
    void companyValidationKeepsTheScreenMessages() {
        var e = assertThrows(BusinessException.class, () -> companiesService.validate(company(0, "CNPJ", "1"), 0));
        assertEquals("Informe o código da empresa (número maior que zero).", e.getMessage());
        e = assertThrows(BusinessException.class, () -> companiesService.validate(company(1, "CNPJ", "123"), 0));
        assertEquals("CNPJ inválido. Confira os números digitados.", e.getMessage());
        e = assertThrows(
                BusinessException.class, () -> companiesService.validate(company(1, "CPF", "111.111.111-11"), 0));
        assertEquals("CPF inválido. Confira os números digitados.", e.getMessage());
        when(companies.codeInUse(1, 0)).thenReturn(true);
        e = assertThrows(
                BusinessException.class, () -> companiesService.validate(company(1, "CNPJ", "11.222.333/0001-81"), 0));
        assertEquals("Já existe outra empresa com o código 1.", e.getMessage());
    }

    @Test
    void companyStoresDigitsAndStreetWithNumber() {
        var v = companiesService.validate(company(2, "CNPJ", "11.222.333/0001-81"), 0);
        assertEquals("11222333000181", v.values().cnpj());
        assertNull(v.values().cpf());
        assertEquals("15910000", v.values().zipCode());
        assertEquals("RUA A, 10", v.values().address());
        assertNull(v.logo()); // no logo sent: keep
    }

    private static CompanySaveDTO withCity(Integer cityId, String city, String state) {
        var c = company(2, "CNPJ", "11.222.333/0001-81");
        return new CompanySaveDTO(
                c.code(),
                c.legalName(),
                c.tradeName(),
                c.documentType(),
                c.document(),
                c.cei(),
                c.caepf(),
                c.cno(),
                c.stateRegistration(),
                c.zipCode(),
                c.address(),
                c.number(),
                c.complement(),
                c.district(),
                cityId,
                city,
                state,
                c.phone(),
                c.hourBankReceiptMessage(),
                c.periodStart(),
                c.periodEnd(),
                c.logoBase64(),
                c.removeLogo());
    }

    @Test
    void companyCityIsStoredAsTheLegacyDid() {
        // a city 0 already stored (sent back by the screen) without a typed name stays 0, as before
        assertEquals(
                0,
                companiesService.validate(withCity(0, null, null), 0).values().cityId());
        assertNull(companiesService
                .validate(withCity(null, null, null), 0)
                .values()
                .cityId());
        assertEquals(
                5,
                companiesService.validate(withCity(5, null, null), 0).values().cityId());
        when(companies.cityIdByName("SP", "SOROCABA")).thenReturn(9);
        assertEquals(
                9,
                companiesService
                        .validate(withCity(0, " SOROCABA ", "sp"), 0)
                        .values()
                        .cityId());
    }

    @Test
    void restrictedUserCannotCreateNorReachAnotherCompany() {
        var e = assertThrows(
                ForbiddenException.class,
                () -> companiesService.create(company(2, "CNPJ", "11.222.333/0001-81"), ONLY_7));
        assertEquals("Seu usuário é restrito a algumas empresas e não pode criar empresas novas.", e.getMessage());
        assertThrows(ForbiddenException.class, () -> companiesService.getById(8, ONLY_7));
        assertThrows(ForbiddenException.class, () -> companiesService.delete(8, ONLY_7));
        verify(companies, never()).markDeleted(anyInt());
    }

    @Test
    void companyWithActiveEmployeesIsNotDeleted() {
        when(lookups.countActiveEmployees(RegistrationType.COMPANY, 7)).thenReturn(3);
        var e = assertThrows(BusinessException.class, () -> companiesService.delete(7, ONLY_7));
        assertEquals(
                "Não é possível excluir: 3 pessoa(s) ativa(s) estão nesta empresa. Transfira-as antes.",
                e.getMessage());
        when(companies.find(9)).thenReturn(null);
        assertThrows(NotFoundException.class, () -> companiesService.getById(9, ALL));
    }

    @Test
    void sameDocumentOnlyWarns() {
        when(companies.insert(any(), any())).thenReturn(5);
        when(companies.sameDocument(true, 5, "11222333000181")).thenReturn(List.of("1 – MATRIZ"));
        var r = companiesService.create(company(2, "CNPJ", "11.222.333/0001-81"), ALL);
        assertEquals(5, r.id());
        assertTrue(r.warning().startsWith("Atenção: o mesmo CNPJ também está na(s) empresa(s) 1 – MATRIZ."));
    }

    /* ---------------- schedules ---------------- */

    private static ScheduleDayDTO day(String type, String start, String mealStart, String mealEnd, String end) {
        return new ScheduleDayDTO(
                null, null, type, null, null, null, null, null, null, start, null, mealStart, null, mealEnd, null, end,
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
    }

    private static ScheduleSaveDTO schedule(List<ScheduleDayDTO> days) {
        return new ScheduleSaveDTO(101, "COMERCIAL", "workday", null, null, null, false, null, days);
    }

    /** what the screen sends back after a GET (the same fields, without the id) */
    private static ScheduleSaveDTO asSaved(ScheduleDTO d) {
        return new ScheduleSaveDTO(
                d.code(),
                d.description(),
                d.type(),
                d.weeklyHours(),
                d.breakATime(),
                d.breakBTime(),
                d.singleFlexible(),
                d.art71Time(),
                d.days());
    }

    private static List<ScheduleDayDTO> week() {
        List<ScheduleDayDTO> l = new ArrayList<>();
        l.add(day("weeklyRest", null, null, null, null));
        for (int i = 1; i <= 5; i++) l.add(day("workday", "08:00", "12:00", "13:00", "17:00"));
        l.add(day("free", null, null, null, null));
        return l;
    }

    @Test
    void scheduleIsBuiltInMinutes() {
        var row = SchedulesService.build(schedule(week()), true);
        assertEquals(0, row.weeklyRestDay());
        assertNull(row.extraWeeklyRestDays());
        assertNull(row.extraCompensatedDays());
        assertEquals(SchedulesService.NO_DAY, row.compensatedDay());
        assertEquals(5 * 480, row.weeklyMinutes());
        var monday = row.days().get(1);
        assertEquals(480, monday.times().get("entrada"));
        assertEquals(480, monday.worked());
        assertEquals(480, monday.deducted());
        assertEquals(SchedulesService.DEFAULT_ROLLOVER, monday.times().get("virada"));
        assertEquals(480, monday.alternativeReference());
        assertNull(row.days().get(0).times().get("entrada"));
        assertNull(SchedulesService.build(schedule(week()), false).days().get(1).alternativeReference());
    }

    @Test
    void scheduleChecksKeepTheMessages() {
        List<ScheduleDayDTO> l = week();
        l.set(2, day("workday", "08:00", "07:00", null, null));
        var e = assertThrows(BusinessException.class, () -> SchedulesService.build(schedule(l), true));
        assertTrue(e.getMessage().startsWith("Terça: os horários precisam estar em ordem."));
        e = assertThrows(BusinessException.class, () -> SchedulesService.build(schedule(week().subList(0, 6)), true));
        assertEquals("Configuração dos dias incompleta.", e.getMessage());
        List<ScheduleDayDTO> noEntry = week();
        noEntry.set(1, day("workday", null, null, null, null));
        e = assertThrows(BusinessException.class, () -> SchedulesService.build(schedule(noEntry), true));
        assertEquals(
                "Segunda: informe a Entrada 01 ou mude o tipo do dia para DSR, Compensado ou Dia livre.",
                e.getMessage());
    }

    @Test
    void scheduleWithTwoWeeklyRestDays() {
        // escala 5x2: domingo e sábado como DSR; o primeiro na semana fica em cd_dsr (como antes), o outro em
        // cd_dsr_extra
        List<ScheduleDayDTO> l = week();
        l.set(6, day("weeklyRest", null, null, null, null));
        var row = SchedulesService.build(schedule(l), true);
        assertEquals(0, row.weeklyRestDay());
        assertEquals(1 << 6, row.extraWeeklyRestDays());
        assertNull(row.extraCompensatedDays());
        assertEquals(5 * 480, row.weeklyMinutes());
        var dto = SchedulesService.toDTO(row);
        assertEquals("weeklyRest", dto.days().get(0).type());
        assertEquals("weeklyRest", dto.days().get(6).type());
        assertEquals(row, SchedulesService.build(asSaved(dto), true));
    }

    @Test
    void scheduleWithAnyCombinationOfDays() {
        // 4x3: domingo, sexta e sábado como DSR (seg a qui de jornada); e um horário com dois dias compensados
        List<ScheduleDayDTO> l = week();
        l.set(5, day("weeklyRest", null, null, null, null));
        l.set(6, day("weeklyRest", null, null, null, null));
        var row = SchedulesService.build(schedule(l), true);
        assertEquals(0, row.weeklyRestDay());
        assertEquals((1 << 5) | (1 << 6), row.extraWeeklyRestDays());
        assertEquals(4 * 480, row.weeklyMinutes());
        List<ScheduleDayDTO> comp = week();
        comp.set(4, day("compensated", null, null, null, null));
        comp.set(6, day("compensated", null, null, null, null));
        var compRow = SchedulesService.build(schedule(comp), true);
        assertEquals(4, compRow.compensatedDay());
        assertEquals(1 << 6, compRow.extraCompensatedDays());
        var dto = SchedulesService.toDTO(compRow);
        assertEquals("compensated", dto.days().get(4).type());
        assertEquals("compensated", dto.days().get(6).type());
        assertEquals("weeklyRest", dto.days().get(0).type());
        assertEquals(compRow, SchedulesService.build(asSaved(dto), true));
        // continua exigindo pelo menos um dia de jornada
        List<ScheduleDayDTO> none = new ArrayList<>();
        for (int i = 0; i < 7; i++) none.add(day("weeklyRest", null, null, null, null));
        var e = assertThrows(BusinessException.class, () -> SchedulesService.build(schedule(none), true));
        assertEquals("O horário precisa ter pelo menos um dia de jornada.", e.getMessage());
    }

    @Test
    void scheduleRoundTripsThroughTheScreen() {
        var row = SchedulesService.build(schedule(week()), true);
        var dto = SchedulesService.toDTO(new SchedulesDAO.ScheduleRow(
                1,
                row.code(),
                row.description(),
                row.byWorkday(),
                row.compensatesLateness(),
                row.weeklyRestDay(),
                row.extraWeeklyRestDays(),
                row.compensatedDay(),
                row.extraCompensatedDays(),
                row.weeklyMinutes(),
                row.breakAMinutes(),
                row.breakBMinutes(),
                row.singleFlexible(),
                row.art71Minutes(),
                row.days(),
                null));
        assertEquals("weeklyRest", dto.days().get(0).type());
        assertEquals("free", dto.days().get(6).type());
        assertEquals("08:00", dto.days().get(1).start());
        assertEquals(1, dto.days().get(1).startDay());
        assertEquals("40:00", dto.weeklyHours());
        assertEquals(row, SchedulesService.build(asSaved(dto), true));
    }

    @Test
    void scheduleInUseIsNotDeleted() {
        when(lookups.countActiveEmployees(RegistrationType.SCHEDULE, 4)).thenReturn(2);
        var e = assertThrows(BusinessException.class, () -> schedulesService.delete(4));
        assertEquals(
                "Não é possível excluir: 2 pessoa(s) ativa(s) usam este horário. Troque o horário delas antes.",
                e.getMessage());
        when(schedules.update(eq(5), any())).thenReturn(false);
        assertThrows(NotFoundException.class, () -> schedulesService.update(5, schedule(week())));
    }

    /* ---------------- overtime tables ---------------- */

    private static OvertimeTableDTO table(List<OvertimeBandDTO> bands) {
        return new OvertimeTableDTO(
                null,
                3,
                "TABELA",
                "D",
                false,
                false,
                false,
                false,
                List.of(new OvertimeDayDTO(1, "Segunda", bands, EventRefDTO.of(9, null, null), null, null)));
    }

    @Test
    void overtimeBandsAreSavedInOrder() {
        when(events.isActive(anyInt())).thenReturn(true);
        when(tables.insert(any())).thenReturn(50);
        int id = overtime.save(
                table(List.of(
                        new OvertimeBandDTO(1, null, null, null, "02:00"),
                        new OvertimeBandDTO(2, null, null, null, ""))),
                "D");
        assertEquals(50, id);
        verify(tables).deleteItems(50);
        verify(tables).insertItem(50, 1, 1, "H", 1, 120);
        verify(tables).insertItem(50, 2, 1, "H", 2, RegistrationRules.OVERTIME_MAX);
        verify(tables).insertItem(50, 9, 1, "S", 1, RegistrationRules.OVERTIME_MAX);
    }

    @Test
    void overtimeChecksKeepTheMessages() {
        when(events.isActive(anyInt())).thenReturn(true);
        when(tables.insert(any())).thenReturn(50);
        var e = assertThrows(
                BusinessException.class,
                () -> overtime.save(
                        table(List.of(
                                new OvertimeBandDTO(1, null, null, null, ""),
                                new OvertimeBandDTO(2, null, null, null, "03:00"))),
                        "D"));
        assertEquals(
                "Tabela de HE diurna – Segunda: existe faixa depois da faixa \"até 99:59\". Remova as faixas seguintes.",
                e.getMessage());
        when(events.isActive(7)).thenReturn(false);
        e = assertThrows(
                BusinessException.class,
                () -> overtime.save(table(List.of(new OvertimeBandDTO(7, null, null, null, "01:00"))), "N"));
        assertEquals(
                "Tabela de HE noturna – Segunda – 1º intervalo: evento não encontrado ou excluído.", e.getMessage());
    }

    /* ---------------- who uses ---------------- */

    @Test
    void usedByIsACsvInTheCallerCompanies() {
        RegistrationLookupsService service = new RegistrationLookupsService(lookups, events);
        when(lookups.usedBy(RegistrationType.SCHEDULE, 4, List.of(7)))
                .thenReturn(List.of(new RegistrationLookupsDAO.UsedByRow(
                        101, "COMERCIAL; 08-17", " 12 ", "ANA", "12345678901", "MATRIZ")));
        var f = service.usedBy("schedule", 4, ONLY_7);
        assertEquals("colaboradores_schedule_4.csv", f.fileName());
        String csv = new String(f.content(), StandardCharsets.UTF_8);
        assertTrue(csv.startsWith("﻿Código horário;Descrição horário;Folha;Nome;CPF;Empresa\r\n"));
        assertTrue(csv.endsWith("101;\"COMERCIAL; 08-17\";12;ANA;123.456.789-01;MATRIZ"));
        verify(lookups, never()).usedBy(any(), anyInt(), eq(null));
    }

    @Test
    void percentageOfTheHourBankIsLimited() {
        assertNull(ParametersService.percentage(null, "x"));
        assertEquals(BigDecimal.TEN, ParametersService.percentage(BigDecimal.TEN, "x"));
        var e = assertThrows(
                BusinessException.class,
                () -> ParametersService.percentage(BigDecimal.valueOf(1001), "percentual de crédito"));
        assertEquals("Banco de horas: percentual de crédito inválido.", e.getMessage());
    }

    @Test
    void wizardFindsOvertimeEvents() {
        var he = new SimpleParameterService.BaseEvent(1, 10, "HORA EXTRA 50%", 1.5);
        var night = new SimpleParameterService.BaseEvent(2, 11, "HORA EXTRA 50% NOTURNA", 1.5);
        assertTrue(SimpleParameterService.isOvertime(he));
        assertFalse(SimpleParameterService.isOvertime(night));
        assertTrue(SimpleParameterService.matches("CREDITO COMPENSACAO", "Crédito Compensação"));
    }
}
