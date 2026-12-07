package com.projecterp.ponto.services.ppe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.ppe.CaepiDAO;
import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.Roles;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The shared PPE rules without HTTP and without SQL (DAOs mocked). */
class PpeServiceTest {
    private final PpeDAO dao = mock(PpeDAO.class);
    private final CaepiService caepi = mock(CaepiService.class);
    private final com.projecterp.ponto.dao.scope.CompanyScopeDAO scopeDao =
            mock(com.projecterp.ponto.dao.scope.CompanyScopeDAO.class);
    private final PpeService service =
            new PpeService(dao, caepi, new com.projecterp.ponto.services.scope.CompanyScopeService(scopeDao));

    static PpeCaller caller(List<Integer> companies, boolean device, Set<Long> employees) {
        return PpeCaller.of(new CredentialsDTO(
                1L,
                1L,
                device ? "device:tablet" : "almox",
                "acme",
                "project_erp_new",
                companies,
                false,
                device,
                device ? 9L : null,
                employees,
                device ? Roles.forDevice(false) : Roles.forPanelUser(false, false),
                "10.0.0.1"));
    }

    @Test
    void officialRegistryWinsOverTheSavedValidity() {
        LocalDate today = LocalDate.of(2026, 11, 23);
        var official = new CaepiDAO.Validity(LocalDate.of(2026, 11, 20), "VENCIDO");
        var s = PpeService.caState("123", LocalDate.of(2030, 1, 1), "INFORMADO", official, today);
        assertEquals("2026-11-20", s.validUntil());
        assertEquals("VENCIDO", s.status());
        assertTrue(s.official());
        assertTrue(s.expired());
        assertEquals(-3L, s.daysLeft());
        var saved = PpeService.caState("123", LocalDate.of(2026, 12, 3), "INFORMADO", null, today);
        assertFalse(saved.official());
        assertFalse(saved.expired());
        assertEquals(10L, saved.daysLeft());
        var noCa = PpeService.caState(null, null, null, null, today);
        assertNull(noCa.validUntil());
        assertNull(noCa.daysLeft());
    }

    @Test
    void materialsCarryTheStockPerWarehouseAndTheCaSituation() {
        var row = new PpeDAO.MaterialRow(
                7,
                "LUVA01",
                "LUVA",
                "EPI",
                "123",
                null,
                null,
                null,
                null,
                90,
                new BigDecimal("12.50"),
                2,
                null,
                true,
                true,
                false,
                null,
                5,
                3);
        when(dao.stockByMaterial(List.of(7))).thenReturn(Map.of(7, Map.of("1", 4, "2", 1)));
        when(caepi.validity(Set.of("123"))).thenReturn(Map.of());
        var m = service.materials(List.of(row)).getFirst();
        assertEquals(Map.of("1", 4, "2", 1), m.stockByWarehouse());
        assertEquals(new BigDecimal("12.50"), m.unitPrice());
        assertFalse(m.caOfficial());
    }

    @Test
    void stockLockRefusesANegativeBalance() {
        when(dao.stockControl(7)).thenReturn(new PpeDAO.StockControl("LUVA", true));
        when(dao.addStock("1", 7, -3)).thenReturn(-2);
        var e = assertThrows(
                BusinessException.class,
                () -> service.adjustStock(
                        new PpeService.StockMove(7, "1", -3, "ENTREGA", "almox", 10, null, null, true)));
        assertEquals("Sem estoque de LUVA no almoxarifado 1 (faltam 2).", e.getMessage());
        verify(dao, never()).insertTransaction(any());
    }

    @Test
    void materialWithoutStockControlOnlyGetsTheTransaction() {
        when(dao.stockControl(7)).thenReturn(new PpeDAO.StockControl("UNIFORME", false));
        service.adjustStock(new PpeService.StockMove(7, "1", -3, "ENTREGA", "almox", 10, null, null, true));
        verify(dao, never()).addStock(any(), any(Integer.class), any(Integer.class));
        verify(dao).insertTransaction(any());
    }

    @Test
    void faceWithoutDescriptorIsNotChecked() {
        var v = service.verifyFace(5, List.of(1.0, 2.0));
        assertFalse(v.verified());
        assertEquals("rosto não lido na foto", v.warning());
    }

    @Test
    void onlyAMaterialsManagerUsesTheWarehouseInTheApp() {
        when(dao.managerName(5)).thenReturn("MARIA");
        assertEquals(
                "gestor MARIA", service.asManager(caller(null, true, null), 5).login());
        var e = assertThrows(ForbiddenException.class, () -> service.managerName(6));
        assertEquals("PPE_MANAGER_REQUIRED", e.getCode());
        assertThrows(ForbiddenException.class, () -> service.managerName(null));
    }

    @Test
    void employeeOfAnotherCompanyOrWithoutTheCredentialIsRefused() {
        when(scopeDao.countOutside(Set.of(5), List.of(1))).thenReturn(1);
        var e = assertThrows(
                ForbiddenException.class, () -> service.checkEmployeeAccess(caller(List.of(1), false, Set.of()), 5));
        assertEquals("COMPANY_FORBIDDEN", e.getCode());
        service.checkEmployeeAccess(caller(List.of(2), false, Set.of()), 5); // panel user of the company
        var c = assertThrows(
                ForbiddenException.class, () -> service.checkEmployeeAccess(caller(null, true, Set.of(4L)), 5));
        assertEquals("EMPLOYEE_CREDENTIAL", c.getCode());
        service.checkEmployeeAccess(caller(null, true, Set.of(5L)), 5);
        service.checkEmployeeAccess(caller(null, true, null), 5); // "aviso" mode: not enforced
        service.checkEmployeeAccess(caller(List.of(1), true, Set.of()), null); // no employee asked
    }
}
