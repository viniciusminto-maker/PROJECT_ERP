package com.projecterp.ponto.services.locations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.locations.LocationsDAO;
import com.projecterp.ponto.dtos.locations.FenceSaveDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.model.Geofence;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Geofence math and the location rules of the legacy LocationsService (DAO mocked). */
class LocationsServiceTest {
    private final LocationsDAO dao = mock(LocationsDAO.class);
    private final CompanyScopeService scope = mock(CompanyScopeService.class);
    private final LocationsService service = new LocationsService(dao, scope);

    private static CredentialsDTO who(List<Integer> companies) {
        return new CredentialsDTO(
                1L, 1L, "rh", "acme", "project_erp_new", companies, false, false, null, Set.of(), Set.of(), "ip");
    }

    @Test
    void haversineAndEvaluation() {
        // ~111 km per degree of latitude
        assertEquals(111_195, Math.round(Geofence.distance(0, 0, 1, 0)));
        var fences = List.of(
                new Geofence.Fence(-21.2611, -48.4964, 200, "MATRIZ"),
                new Geofence.Fence(-21.3000, -48.5000, 100, "FILIAL"));
        var inside = Geofence.evaluate(-21.2612, -48.4964, 5L, fences);
        assertFalse(inside.outside());
        assertEquals("MATRIZ", inside.location());
        var outside = Geofence.evaluate(-21.2700, -48.4964, 0L, fences);
        assertTrue(outside.outside());
        assertNull(Geofence.evaluate(null, null, null, fences));
        assertNull(Geofence.evaluate(-21.0, -48.0, null, List.of()));
    }

    @Test
    void signaturePositionText() {
        var p = Geofence.readPosition("-21.2611, -48.4964 (±12 m)");
        assertEquals(-21.2611, p.lat());
        assertEquals(12L, p.accuracy());
        assertNull(Geofence.readPosition("sem local"));
    }

    @Test
    void periodDefaultsAndSwap() {
        var swapped = LocationsService.period("2026-11-30", "2026-11-01");
        assertEquals(LocalDate.of(2026, 11, 1), swapped.from());
        assertEquals(LocalDate.of(2026, 11, 30), swapped.until());
        var def = LocationsService.period("x", null);
        assertEquals(1, def.from().getDayOfMonth());
    }

    @Test
    void searchKeyAndCsvCells() {
        assertEquals("JOAO", LocationsService.searchKey(" joão "));
        assertEquals("123", LocationsService.searchKey("123"));
        assertEquals("\"a;b\"", TextUtils.csvField("a;b"));
        assertEquals("", TextUtils.csvField(null));
    }

    @Test
    void fenceRulesAndScope() {
        when(dao.person(5)).thenReturn(new LocationsDAO.PersonRow(5, "ANA", 10L, "1", 3, "EMPRESA", "RH"));
        assertThrows(
                ForbiddenException.class,
                () -> service.saveFence(5, new FenceSaveDTO(null, 1.0, 1.0, 10.0, "X", true), who(List.of(2))));
        assertEquals(
                "Marque o centro da cerca no mapa.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveFence(
                                        5, new FenceSaveDTO(null, 91.0, 1.0, 10.0, "X", true), who(null)))
                        .getMessage());
        assertEquals(
                "Informe o raio em metros (maior que zero).",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveFence(5, new FenceSaveDTO(null, 1.0, 1.0, 0.4, "X", true), who(null)))
                        .getMessage());
        var r = service.saveFence(5, new FenceSaveDTO(null, -21.2611, -48.4964, 200.4, " MATRIZ ", null), who(null));
        assertEquals("Cerca virtual salva.", r.message());
        verify(dao).insertFence(5, new Geofence.Fence(-21.2611, -48.4964, 200, "MATRIZ"), true, "rh");
    }

    @Test
    void inconsistencySheetListsOnlyPointsOutside() {
        when(dao.employees(any()))
                .thenReturn(List.of(new LocationsDAO.EmployeeRow(
                        5, "ANA", 10L, "7", "EMPRESA", "RH", 2, 2, 1, LocalDateTime.of(2026, 11, 3, 8, 0), true)));
        when(dao.fences(5)).thenReturn(List.of(new LocationsDAO.FenceRow(1, -21.2611, -48.4964, 200L, "MATRIZ", true)));
        when(dao.personPoints(any(Integer.class), any(), any()))
                .thenReturn(List.of(
                        new LocationsDAO.PointRow(
                                LocalDateTime.of(2026, 11, 3, 8, 0), "E", "R1", -21.2611, -48.4964, 5f),
                        new LocationsDAO.PointRow(
                                LocalDateTime.of(2026, 11, 3, 12, 5), "S", "R1", -21.2800, -48.4964, 5f)));
        var file = service.inconsistencies(
                new LocationsService.EmployeeQuery("2026-11-01", "2026-11-30", null, null, null, false), who(null));
        assertEquals(1, file.lines());
        assertEquals("inconsistencias_local_20261101_20261130.csv", file.fileName());
        assertTrue(file.content().startsWith("﻿Colaborador;"));
        assertTrue(file.content().contains("ANA;10;7;EMPRESA;RH;03/11/2026;12:05;Ponto fora da cerca virtual;"));
        assertTrue(file.content().contains(";-21.280000;-48.496400;https://www.google.com/maps?q=-21.28,-48.4964"));
    }
}
