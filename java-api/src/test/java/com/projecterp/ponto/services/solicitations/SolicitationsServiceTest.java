package com.projecterp.ponto.services.solicitations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.scope.CompanyScopeDAO;
import com.projecterp.ponto.dao.solicitations.SolicitationsDAO;
import com.projecterp.ponto.dao.solicitations.SolicitationsDAO.SolicitationRow;
import com.projecterp.ponto.dtos.solicitations.SolicitationApproveDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationRequestDTO;
import com.projecterp.ponto.dtos.timesheet.AllowanceDTO;
import com.projecterp.ponto.dtos.timesheet.IncludeBatchDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.Solicitation;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.TimesheetService;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/** The solicitation rules with the DAOs mocked (no database): scope, duplicates, the approval in the timesheet. */
class SolicitationsServiceTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 10, 30);

    private SolicitationsDAO repo;
    private TimesheetService timesheet;
    private CompanyScopeDAO scopeDao;
    private SolicitationsService service;

    private static CredentialsDTO hr(List<Integer> companies) {
        return new CredentialsDTO(
                1L, 1L, "rh", "acme", "s", companies, false, false, null, Set.of(), Set.of(), "127.0.0.1");
    }

    private static CredentialsDTO device(Set<Long> employees) {
        return new CredentialsDTO(
                null, null, "device:x", "acme", "s", null, false, true, 3L, employees, Set.of(), "127.0.0.1");
    }

    private static SolicitationRow row(Solicitation.Type type, Solicitation.Status status, Integer company) {
        return new SolicitationRow(
                10, 5, company, type, TODAY.minusDays(1), TODAY.minusDays(1), List.of("12:00"), status, 7);
    }

    @BeforeEach
    void setUp() {
        repo = mock(SolicitationsDAO.class);
        timesheet = mock(TimesheetService.class);
        scopeDao = mock(CompanyScopeDAO.class);
        service = new SolicitationsService(repo, timesheet, new CompanyScopeService(scopeDao));
    }

    @Test
    void requestIsStoredWithTheEnglishType() {
        when(repo.activeEmployee(5)).thenReturn(true);
        when(repo.insert(any(), any())).thenReturn(42L);
        var r = service.request(
                new SolicitationRequestDTO(
                        5, "MISSING_PUNCH", TODAY.toString(), null, List.of("12:34"), "esqueci", null, null),
                TODAY,
                device(Set.of(5L)));
        assertEquals(42L, r.id());
        assertEquals(SolicitationsService.SENT, r.message());
        ArgumentCaptor<Solicitation.NewSolicitation> n = ArgumentCaptor.forClass(Solicitation.NewSolicitation.class);
        verify(repo).insert(n.capture(), eq(null));
        assertEquals(Solicitation.Type.MISSING_PUNCH, n.getValue().type());
    }

    @Test
    void duplicatedRequestIs409AndInvalidIs422() {
        when(repo.activeEmployee(5)).thenReturn(true);
        when(repo.samePendingExists(anyInt(), any(), any())).thenReturn(true);
        SolicitationRequestDTO b = new SolicitationRequestDTO(
                5, "MISSING_PUNCH", TODAY.toString(), null, List.of("12:34"), "esqueci", null, null);
        ConflictException c = assertThrows(ConflictException.class, () -> service.request(b, TODAY, hr(null)));
        assertEquals("Já existe um pedido igual para esse dia esperando o RH.", c.getMessage());
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.request(
                        new SolicitationRequestDTO(
                                5, "MISSING_PUNCH", "2099-01-01", null, List.of("08:00"), "futuro", null, null),
                        TODAY,
                        hr(null)));
        assertEquals("Só dá para pedir por dias que já passaram (ou hoje).", e.getMessage());
    }

    @Test
    void deviceNeedsTheEmployeeCredential() {
        ForbiddenException f = assertThrows(ForbiddenException.class, () -> service.ofEmployee(6, device(Set.of(5L))));
        assertEquals("EMPLOYEE_CREDENTIAL", f.getCode());
        assertThrows(ForbiddenException.class, () -> service.cancel(10, 6, device(Set.of(5L))));
        verify(repo, never()).cancelByEmployee(anyLong(), anyInt());
    }

    @Test
    void hrOfAnotherCompanyDoesNotSeeTheRequest() {
        when(repo.find(10)).thenReturn(row(Solicitation.Type.MISSING_PUNCH, Solicitation.Status.PENDING, 2));
        assertThrows(NotFoundException.class, () -> service.photo(10, hr(List.of(1))));
        assertThrows(NotFoundException.class, () -> service.reject(10, "ilegível", hr(List.of(1))));
        verify(repo, never()).reject(anyLong(), anyString(), anyString());
    }

    @Test
    void approvePunchReservesAppliesAndFinishes() {
        when(repo.find(10)).thenReturn(row(Solicitation.Type.MISSING_PUNCH, Solicitation.Status.PENDING, 1));
        when(repo.reserve(10)).thenReturn(true);
        when(timesheet.includeBatch(any(), any()))
                .thenReturn(new TimesheetResultDTO("1 batida(s) incluída(s) em 1 dia(s).", true, null));
        var r = service.approve(
                10, new SolicitationApproveDTO(3, null, null, null, null, null, " ok "), hr(List.of(1)));
        assertEquals("Aprovado: 1 batida(s) incluída(s) em 1 dia(s).", r.message());
        ArgumentCaptor<IncludeBatchDTO> b = ArgumentCaptor.forClass(IncludeBatchDTO.class);
        verify(timesheet).includeBatch(b.capture(), any());
        assertEquals(5, b.getValue().employeeId());
        assertEquals("12:00", b.getValue().days().get(0).hours().get(0).time());
        verify(repo).finishApproval(10, "1 batida(s) incluída(s) em 1 dia(s).", "ok", "rh");
    }

    @Test
    void approveAllowanceUsesTheRequestedEvent() {
        when(repo.find(10)).thenReturn(row(Solicitation.Type.ALLOWANCE, Solicitation.Status.PENDING, 1));
        when(repo.reserve(10)).thenReturn(true);
        when(timesheet.applyAllowance(any(), any()))
                .thenReturn(new TimesheetResultDTO("Abono lançado em 1 dia(s).", true, null));
        service.approve(10, new SolicitationApproveDTO(3, null, null, 9, true, null, null), hr(null));
        ArgumentCaptor<AllowanceDTO> a = ArgumentCaptor.forClass(AllowanceDTO.class);
        verify(timesheet).applyAllowance(a.capture(), any());
        assertEquals(7, a.getValue().sourceEventId());
        assertEquals(List.of(TODAY.minusDays(1)), a.getValue().dates());
    }

    @Test
    void timesheetRefusalKeepsTheRequestPendingAndAnsweredOnesAre422() {
        when(repo.find(10)).thenReturn(row(Solicitation.Type.MISSING_PUNCH, Solicitation.Status.PENDING, 1));
        when(repo.reserve(10)).thenReturn(true);
        when(timesheet.includeBatch(any(), any()))
                .thenThrow(new BusinessException("Escolha a justificativa da inclusão."));
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.approve(
                        10, new SolicitationApproveDTO(null, null, null, null, null, null, null), hr(null)));
        assertEquals("Escolha a justificativa da inclusão.", e.getMessage());
        verify(repo, never()).finishApproval(anyLong(), any(), any(), any());

        when(repo.find(11)).thenReturn(row(Solicitation.Type.MISSING_PUNCH, Solicitation.Status.APPROVED, 1));
        BusinessException done = assertThrows(
                BusinessException.class,
                () -> service.approve(11, new SolicitationApproveDTO(3, null, null, null, null, null, null), hr(null)));
        assertEquals(SolicitationsService.ALREADY_ANSWERED, done.getMessage());
    }

    @Test
    void aTypeOutsideTheKnownValuesIsNeverAppliedAsAnAllowance() {
        when(repo.find(10)).thenReturn(row(null, Solicitation.Status.PENDING, 1));
        BusinessException e = assertThrows(
                BusinessException.class,
                () -> service.approve(10, new SolicitationApproveDTO(3, null, null, 9, true, null, null), hr(null)));
        assertEquals(SolicitationsService.UNKNOWN_TYPE, e.getMessage());
        verify(repo, never()).reserve(anyLong());
        verify(timesheet, never()).applyAllowance(any(), any());
        verify(timesheet, never()).includeBatch(any(), any());
    }

    @Test
    void listDefaultsToPendingAndAllBringsEverything() {
        service.list(null, " ana ", hr(List.of(1)));
        verify(repo).list("PENDING", "ana", List.of(1));
        service.list("all", "", hr(null));
        verify(repo).list(null, "", null);
    }
}
