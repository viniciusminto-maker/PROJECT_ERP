package com.projecterp.ponto.services.classhours;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.classhours.ClassHoursDAO;
import com.projecterp.ponto.dao.log.AuditDAO;
import com.projecterp.ponto.dtos.classhours.ClassHourSaveDTO;
import com.projecterp.ponto.dtos.classhours.ClassLaunchDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The class hour rules of the legacy ClassHoursService, now without HTTP and without SQL (DAOs mocked). */
class ClassHoursServiceTest {
    private final ClassHoursDAO dao = mock(ClassHoursDAO.class);
    private final AuditDAO audit = mock(AuditDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final ClassHoursService service = new ClassHoursService(dao, audit, scope);
    private static final CredentialsDTO WHO = new CredentialsDTO(
            1L, 1L, "rh", "acme", "project_erp_new", null, false, false, null, Set.of(), Set.of(), "10.0.0.1");

    private static ClassHourSaveDTO body(int code, String start, String end, Boolean bonus, BigDecimal factor) {
        return new ClassHourSaveDTO(
                code, "1ª aula", start, end, 50, null, 5, null, true, false, bonus, factor, 1, 2, 3, null);
    }

    @Test
    void validValuesKeepZeroForEmptyOptionalFields() {
        when(dao.eventExists(anyInt())).thenReturn(true);
        var v = service.validate(body(971, "07:00", "7:50", false, null), 0);
        assertEquals(420, v.startMinute());
        assertEquals(470, v.endMinute());
        assertEquals(0, v.lateTolerance());
        assertEquals(5, v.earlyLeaveTolerance());
        assertEquals(BigDecimal.ZERO, v.bonusFactor());
        assertEquals(null, v.bonusEventId());
    }

    @Test
    void legacyMessages() {
        when(dao.eventExists(anyInt())).thenReturn(true);
        assertEquals(
                "Informe o código (1 a 999999).",
                assertThrows(BusinessException.class, () -> service.validate(body(0, "07:00", "07:50", false, null), 0))
                        .getMessage());
        assertEquals(
                "O fim da aula precisa ser depois do início.",
                assertThrows(BusinessException.class, () -> service.validate(body(1, "09:00", "08:00", false, null), 0))
                        .getMessage());
        assertEquals(
                "Informe o início da aula (HH:MM).",
                assertThrows(BusinessException.class, () -> service.validate(body(1, "25:00", "08:00", false, null), 0))
                        .getMessage());
        assertEquals(
                "Escolha o evento de prêmio.",
                assertThrows(
                                BusinessException.class,
                                () -> service.validate(body(1, "07:00", "08:00", true, BigDecimal.ONE), 0))
                        .getMessage());
        when(dao.otherWithCode(971, 0)).thenReturn(true);
        assertEquals(
                "Já existe outra hora-aula com o código 971.",
                assertThrows(
                                BusinessException.class,
                                () -> service.validate(body(971, "07:00", "08:00", false, null), 0))
                        .getMessage());
    }

    @Test
    void updateOfMissingClassHourIs404AndDeleteInUseIsRefused() {
        when(dao.eventExists(anyInt())).thenReturn(true);
        when(dao.update(eq(9), any())).thenReturn(0);
        assertThrows(NotFoundException.class, () -> service.update(9, body(1, "07:00", "08:00", false, null)));
        when(dao.usage(9)).thenReturn(4);
        assertEquals(
                "Esta hora-aula está em 4 aula(s) de professores: tire das aulas antes de excluir.",
                assertThrows(BusinessException.class, () -> service.delete(9)).getMessage());
        verify(dao, never()).delete(9);
    }

    @Test
    void launchDatesByPeriodAndWeekDays() {
        var dates = ClassHoursService.launchDates(
                new ClassLaunchDTO(List.of(1), null, "2030-03-04", "2030-03-10", List.of(1, 3, 5), false, false));
        assertEquals(
                List.of(LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), LocalDate.of(2030, 3, 8)),
                List.copyOf(dates));
        assertThrows(
                BusinessException.class,
                () -> ClassHoursService.launchDates(
                        new ClassLaunchDTO(List.of(1), null, "2030-01-01", "2031-03-01", List.of(1), false, false)));
        assertEquals(
                "Data inválida: 2030-02-30",
                assertThrows(
                                BusinessException.class,
                                () -> ClassHoursService.launchDates(new ClassLaunchDTO(
                                        List.of(1), List.of("2030-02-30"), null, null, null, false, false)))
                        .getMessage());
    }

    @Test
    void onlyTeachersGetClassesUnlessTheUserConfirms() {
        when(dao.person(5)).thenReturn(new ClassHoursDAO.PersonRow(1, "ANA"));
        var refused = new ClassLaunchDTO(List.of(7), List.of("2030-03-04"), null, null, null, false, false);
        assertThrows(BusinessException.class, () -> service.launch(5, refused, WHO));
        verify(dao, never()).makeTeacher(5);

        when(dao.existingClassHours(List.of(7))).thenReturn(List.of(7));
        var confirmed = new ClassLaunchDTO(List.of(7), List.of("2030-03-04"), null, null, null, false, true);
        var r = service.launch(5, confirmed, WHO);
        assertEquals(1, r.launched());
        verify(dao).makeTeacher(5);
        verify(audit).log(eq(WHO), eq("U"), eq("HS_TB_01170"), any());
        verify(dao).insertClass(5, 7, LocalDate.of(2030, 3, 4), 1);
        verify(scope, times(2)).checkPerson(WHO, 5);
    }
}
