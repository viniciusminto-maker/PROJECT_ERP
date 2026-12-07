package com.projecterp.ponto.services.ppe;

import static com.projecterp.ponto.services.ppe.PpeServiceTest.caller;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO;
import com.projecterp.ponto.dtos.ppe.AppRequestDTO;
import com.projecterp.ponto.dtos.ppe.AppRequestItemDTO;
import com.projecterp.ponto.dtos.ppe.InventoryCountDTO;
import com.projecterp.ponto.dtos.ppe.InventoryCountItemDTO;
import com.projecterp.ponto.dtos.ppe.MovementCompleteDTO;
import com.projecterp.ponto.dtos.ppe.MovementCreateDTO;
import com.projecterp.ponto.dtos.ppe.MovementItemInputDTO;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The PPE movement rules of the legacy PpeMovementService, now without HTTP and without SQL (DAOs mocked). */
class PpeMovementServiceTest {
    private final PpeDAO ppe = mock(PpeDAO.class);
    private final PpeMovementDAO movements = mock(PpeMovementDAO.class);
    private final PpeService rules = mock(PpeService.class);
    private final CaepiService caepi = mock(CaepiService.class);
    private final PpePdfService pdf = mock(PpePdfService.class);
    private final PpeMovementService service = new PpeMovementService(ppe, movements, rules, caepi, pdf);
    private final PpeCaller panel = caller(null, false, Set.of());

    private static MovementCreateDTO create(PpeMovementType type, Integer person, MovementItemInputDTO... items) {
        return new MovementCreateDTO(type, person, "1", null, null, List.of(items), null, null, null, null);
    }

    private static PpeMovementDAO.MovementRow movement(String type, String status, Integer company, String offlineId) {
        return movement(type, status, company, offlineId, false);
    }

    private static PpeMovementDAO.MovementRow movement(
            String type, String status, Integer company, String offlineId, boolean fromEmployee) {
        return new PpeMovementDAO.MovementRow(
                10,
                "ENT-000010",
                type,
                status,
                5,
                "JOSE",
                12L,
                company,
                "ACME",
                "123",
                "SOLDADOR",
                "1",
                "CENTRAL",
                null,
                null,
                null,
                null,
                null,
                "almox",
                OffsetDateTime.now(),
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
                null,
                null,
                null,
                null,
                offlineId,
                null,
                null,
                null,
                null,
                fromEmployee);
    }

    private void validDelivery() {
        when(ppe.personCompany(5, true)).thenReturn(Optional.of(new PpeDAO.PersonCompany(1)));
        when(ppe.warehouseName("1", true)).thenReturn("CENTRAL");
        when(ppe.materialStates(List.of(7)))
                .thenReturn(Map.of(7, new PpeDAO.MaterialState(7, true, new BigDecimal("3.50"), true)));
    }

    @Test
    void createWritesTheMovementWithItsCode() {
        validDelivery();
        when(movements.insertMovement(any())).thenReturn(42);
        var r = service.create(create(PpeMovementType.DELIVERY, 5, new MovementItemInputDTO(7, 2, null)), panel);
        assertEquals(42, r.id());
        assertEquals("Requisição criada: confirme com o rosto para concluir.", r.message());
        verify(movements).setCode(42, "ENT-000042");
        verify(movements).insertItem(42, 7, 2, new BigDecimal("3.50"), null);
    }

    @Test
    void createRefusesWhatTheLegacyRefused() {
        assertEquals(
                "Tipo de movimento inválido.",
                assertThrows(BusinessException.class, () -> service.create(create(null, 5), panel))
                        .getMessage());
        // employee of another company: the same message as a missing one
        when(ppe.personCompany(5, true)).thenReturn(Optional.of(new PpeDAO.PersonCompany(2)));
        assertEquals(
                "Escolha o transportador.",
                assertThrows(
                                BusinessException.class,
                                () -> service.create(
                                        create(PpeMovementType.TRANSFER, 5), caller(List.of(1), false, Set.of())))
                        .getMessage());
        validDelivery();
        assertEquals(
                "Inclua pelo menos um item com quantidade.",
                assertThrows(
                                BusinessException.class,
                                () -> service.create(
                                        create(PpeMovementType.DELIVERY, 5, new MovementItemInputDTO(7, 0, null)),
                                        panel))
                        .getMessage());
        assertEquals(
                "O mesmo material está repetido: some as quantidades numa linha só.",
                assertThrows(
                                BusinessException.class,
                                () -> service.create(
                                        create(
                                                PpeMovementType.DELIVERY,
                                                5,
                                                new MovementItemInputDTO(7, 1, null),
                                                new MovementItemInputDTO(7, 2, null)),
                                        panel))
                        .getMessage());
    }

    @Test
    void transferNeedsAnotherActiveDestination() {
        validDelivery();
        var b = new MovementCreateDTO(
                PpeMovementType.TRANSFER,
                5,
                "1",
                "1",
                null,
                List.of(new MovementItemInputDTO(7, 1, null)),
                null,
                null,
                null,
                null);
        assertEquals(
                "Escolha o almoxarifado de destino (diferente da origem).",
                assertThrows(BusinessException.class, () -> service.create(b, panel))
                        .getMessage());
    }

    @Test
    void offlineResendAnswersTheSameMovement() {
        validDelivery();
        when(movements.movementByOfflineId("abc")).thenReturn(9);
        var b = new MovementCreateDTO(
                PpeMovementType.DELIVERY,
                5,
                "1",
                null,
                null,
                List.of(new MovementItemInputDTO(7, 1, null)),
                "abc",
                null,
                null,
                null);
        var r = service.create(b, panel);
        assertTrue(r.duplicate());
        assertEquals(9, r.id());
        verify(movements, never()).insertMovement(any());
    }

    @Test
    void returnGetsTheDefaultReason() {
        validDelivery();
        when(ppe.defaultReason(1, 0)).thenReturn(33);
        when(movements.insertMovement(any())).thenReturn(50);
        service.create(create(PpeMovementType.RETURN, 5, new MovementItemInputDTO(7, 1, null)), panel);
        verify(movements).insertItem(50, 7, 1, new BigDecimal("3.50"), 33);
        verify(movements).setCode(50, "DEV-000050");
    }

    @Test
    void movementOfAnotherCompanyIsNotFound() {
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "PENDENTE", 2, null));
        assertThrows(NotFoundException.class, () -> service.detail(10, caller(List.of(1), false, Set.of())));
        assertThrows(NotFoundException.class, () -> service.cancel(10, null, caller(List.of(1), false, Set.of())));
    }

    @Test
    void completeChecksStatusResendAndConfirmation() {
        var done = new MovementCompleteDTO(null, null, null, null, null, null, null, null, null, "abc", null);
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "CONCLUIDO", 1, "abc"));
        var r = service.complete(10, done, panel);
        assertTrue(r.duplicate());
        assertEquals("Já registrado.", r.message());
        var other = new MovementCompleteDTO(null, null, null, null, null, null, null, null, null, null, null);
        assertEquals(
                "Este movimento já foi concluído ou cancelado.",
                assertThrows(BusinessException.class, () -> service.complete(10, other, panel))
                        .getMessage());

        when(movements.movement(10)).thenReturn(movement("ENTREGA", "PENDENTE", 1, null));
        assertEquals(
                "Tire a foto da pessoa (câmera) ou confirme com a senha.",
                assertThrows(BusinessException.class, () -> service.complete(10, other, panel))
                        .getMessage());
        var password = new MovementCompleteDTO(null, "password", "x", null, null, null, null, null, null, null, null);
        var device = caller(null, true, null);
        assertEquals(
                "Confirmação por senha só com o login do almoxarifado (usuário do site).",
                assertThrows(ForbiddenException.class, () -> service.complete(10, password, device))
                        .getMessage());
        when(movements.passwordHashes("almox")).thenReturn(List.of());
        assertEquals(
                "Senha incorreta.",
                assertThrows(ForbiddenException.class, () -> service.complete(10, password, panel))
                        .getMessage());
        verify(movements, never()).complete(anyInt(), any());
    }

    @Test
    void completionWritesTheTimeInWholeMillisecondsAndTheGeoAsTheLegacyToFixed() {
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "PENDENTE", 1, null));
        when(movements.movementItems(10)).thenReturn(List.of());
        when(movements.now()).thenReturn(OffsetDateTime.parse("2026-11-23T17:05:00.123456Z"));
        // the warehouse login of the app offline: the password was checked on the device
        var warehouse = PpeCaller.of(new com.projecterp.ponto.security.CredentialsDTO(
                1L,
                1L,
                "almox",
                "acme",
                "project_erp_new",
                null,
                false,
                true,
                9L,
                null,
                com.projecterp.ponto.utils.Roles.forDevice(true),
                "10.0.0.1"));
        var b = new MovementCompleteDTO(
                null,
                "password",
                null,
                true,
                null,
                null,
                null,
                null,
                new com.projecterp.ponto.dtos.ppe.GeoDTO(-23.550005, -46.6333),
                null,
                null);
        service.complete(10, b, warehouse);
        verify(movements)
                .complete(
                        eq(10),
                        org.mockito.ArgumentMatchers.argThat(
                                c -> c.completedAt().equals(OffsetDateTime.parse("2026-11-23T17:05:00.123Z"))
                                        && "-23.55000, -46.63330".equals(c.geolocation())
                                        && "CONCLUIDO".equals(c.status())
                                        && "SENHA:almox".equals(c.confirmation())));
    }

    @Test
    void chosenWarehouseMustBeActive() {
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "PENDENTE", 1, null));
        var b = new MovementCompleteDTO("NAOEXISTE", null, null, null, null, null, null, null, null, null, null);
        assertEquals(
                "Escolha o almoxarifado.",
                assertThrows(BusinessException.class, () -> service.complete(10, b, panel))
                        .getMessage());
        verify(movements, never()).setWarehouse(anyInt(), anyString());
    }

    @Test
    void cancelOnlyAPendingMovement() {
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "CONCLUIDO", 1, null));
        when(movements.cancel(eq(10), eq("almox"), any())).thenReturn(false);
        assertEquals(
                "Só dá para cancelar um movimento pendente.",
                assertThrows(BusinessException.class, () -> service.cancel(10, "x", panel))
                        .getMessage());
    }

    @Test
    void termsNeedCompletedMovements() {
        assertEquals(
                "Marque pelo menos um movimento concluído.",
                assertThrows(BusinessException.class, () -> service.terms(List.of(), null, panel))
                        .getMessage());
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "PENDENTE", 1, null));
        assertEquals(
                "Nenhum dos marcados tem termo (só movimentos concluídos geram termo).",
                assertThrows(BusinessException.class, () -> service.terms(List.of(10), "pdf", panel))
                        .getMessage());
        assertEquals(
                "O termo sai depois da confirmação com o rosto.",
                assertThrows(BusinessException.class, () -> service.term(10, panel))
                        .getMessage());
    }

    @Test
    void appTermIsOnlyForTheEmployee() {
        when(movements.movement(10)).thenReturn(movement("ENTREGA", "CONCLUIDO", 1, null));
        assertEquals(
                "Este termo não é deste colaborador.",
                assertThrows(ForbiddenException.class, () -> service.appTerm(10, 6, panel))
                        .getMessage());
    }

    @Test
    void inventoryCountsAndAdjustsTheDifferences() {
        when(ppe.warehouseName("1", false)).thenReturn("CENTRAL");
        when(ppe.materialStates(List.of(7, 8)))
                .thenReturn(Map.of(
                        7, new PpeDAO.MaterialState(7, true, null, true),
                        8, new PpeDAO.MaterialState(8, true, null, true)));
        when(movements.insertInventory("1", null, "almox", null)).thenReturn(3);
        when(ppe.stockQuantity("1", 7, true)).thenReturn(5);
        when(ppe.stockQuantity("1", 8, true)).thenReturn(2);
        when(movements.now()).thenReturn(OffsetDateTime.now());
        var r = service.inventory(
                new InventoryCountDTO(
                        "1",
                        List.of(new InventoryCountItemDTO(7, 5), new InventoryCountItemDTO(8, 4)),
                        null,
                        null,
                        null),
                panel);
        assertEquals("INV-000003", r.code());
        assertEquals(1, r.divergentCount());
        assertEquals(
                "Inventário INV-000003 concluído: 2 item(ns) contado(s), 1 com diferença (estoque ajustado).",
                r.message());
        verify(rules)
                .adjustStock(new PpeService.StockMove(
                        8, "1", 2, "INVENTARIO", "almox", null, "INV-000003: 2 -> 4", null, false));
        assertEquals(
                "Item repetido na contagem.",
                assertThrows(
                                BusinessException.class,
                                () -> PpeMovementService.countedItems(
                                        List.of(new InventoryCountItemDTO(7, 1), new InventoryCountItemDTO(7, 2))))
                        .getMessage());
    }

    @Test
    void appRequestNeedsAManagerAndRespectsThePendingLimit() {
        when(ppe.personCompany(5, true)).thenReturn(Optional.of(new PpeDAO.PersonCompany(1)));
        when(ppe.materialStates(List.of(7))).thenReturn(Map.of(7, new PpeDAO.MaterialState(7, true, null, true)));
        when(movements.pendingRequests(5)).thenReturn(5);
        var b = new AppRequestDTO(5, List.of(new AppRequestItemDTO(7, 150)), null);
        assertEquals(
                "Você já tem 5 requisições aguardando entrega. Aguarde o almoxarifado.",
                assertThrows(BusinessException.class, () -> service.appRequest(b, panel))
                        .getMessage());
        assertEquals(99, PpeMovementService.requestItems(b.items()).getFirst().quantity());
        when(ppe.personCompany(6, true)).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> service.appRequest(new AppRequestDTO(6, List.of(), null), panel));
    }

    @Test
    void zipNamesHaveNoAccents() {
        assertEquals("JOSE_DA_CONCEICAO", PpeMovementService.fileName("JOSÉ DA CONCEIÇÃO"));
    }
    /* ---------------- disposal of an item that is with the employee ---------------- */

    private static MovementCreateDTO disposal(boolean fromEmployee, int quantity) {
        return new MovementCreateDTO(
                PpeMovementType.DISPOSAL,
                5,
                "1",
                null,
                null,
                List.of(new MovementItemInputDTO(7, quantity, null)),
                null,
                null,
                null,
                fromEmployee);
    }

    private static com.projecterp.ponto.dtos.ppe.PossessionDTO holds(int balance) {
        return new com.projecterp.ponto.dtos.ppe.PossessionDTO(
                7,
                "LUVA DE VAQUETA",
                "12345",
                com.projecterp.ponto.enums.PpeMaterialType.PPE,
                false,
                balance,
                null,
                null);
    }

    @Test
    void disposalFromTheEmployeeCannotExceedWhatTheEmployeeHolds() {
        validDelivery();
        when(movements.possession(5)).thenReturn(List.of(holds(2)));
        var e = assertThrows(BusinessException.class, () -> service.create(disposal(true, 3), panel));
        assertEquals("O colaborador está com só 2 de LUVA DE VAQUETA: informe até 2 para descartar.", e.getMessage());
        when(movements.possession(5)).thenReturn(List.of());
        assertTrue(assertThrows(BusinessException.class, () -> service.create(disposal(true, 1), panel))
                .getMessage()
                .startsWith("O colaborador não está com este material"));
        verify(movements, never()).insertMovement(any());
    }

    @Test
    void disposalFromTheEmployeeIsStoredWithTheFlag() {
        validDelivery();
        when(movements.possession(5)).thenReturn(List.of(holds(2)));
        when(movements.insertMovement(any())).thenReturn(60);
        service.create(disposal(true, 2), panel);
        verify(movements)
                .insertMovement(org.mockito.ArgumentMatchers.argThat(n -> n.fromEmployee() && n.personId() == 5));
        // without the flag nothing is checked against the possession (a disposal from the stock, as before)
        when(movements.insertMovement(any())).thenReturn(61);
        service.create(disposal(false, 99), panel);
        verify(movements).insertMovement(org.mockito.ArgumentMatchers.argThat(n -> !n.fromEmployee()));
    }

    private static PpeMovementDAO.ItemRow item(int quantity) {
        return new PpeMovementDAO.ItemRow(
                7,
                quantity,
                null,
                null,
                null,
                4,
                null,
                "LUVA01",
                "LUVA DE VAQUETA",
                "EPI",
                null,
                false,
                "DESGASTE",
                null,
                90);
    }

    private PpeCaller warehouseDevice() {
        return PpeCaller.of(new com.projecterp.ponto.security.CredentialsDTO(
                1L,
                1L,
                "almox",
                "acme",
                "project_erp_new",
                null,
                false,
                true,
                9L,
                null,
                com.projecterp.ponto.utils.Roles.forDevice(true),
                "10.0.0.1"));
    }

    private static MovementCompleteDTO byPasswordOffline() {
        return new MovementCompleteDTO(null, "password", null, true, null, null, null, null, null, null, null);
    }

    @Test
    void completingADisposalFromTheEmployeeDoesNotTouchTheStock() {
        when(movements.movement(10)).thenReturn(movement("DESCARTE", "PENDENTE", 1, null, true));
        when(movements.movementItems(10)).thenReturn(List.of(item(2)));
        when(movements.possession(5)).thenReturn(List.of(holds(2)));
        when(movements.now()).thenReturn(OffsetDateTime.parse("2026-11-23T17:05:00Z"));
        service.complete(10, byPasswordOffline(), warehouseDevice());
        verify(rules, never()).adjustStock(any());
        verify(ppe)
                .insertTransaction(org.mockito.ArgumentMatchers.argThat(t -> t.quantity() == 0
                        && "DESCARTE".equals(t.type())
                        && t.notes().contains("2x descartado(s) pelo colaborador (estava com ele): DESGASTE")));
        verify(movements).complete(eq(10), org.mockito.ArgumentMatchers.argThat(c -> "CONCLUIDO".equals(c.status())));
    }

    @Test
    void completingADisposalFromTheEmployeeRechecksThePossession() {
        when(movements.movement(10)).thenReturn(movement("DESCARTE", "PENDENTE", 1, null, true));
        when(movements.movementItems(10)).thenReturn(List.of(item(2)));
        when(movements.possession(5)).thenReturn(List.of(holds(1))); // returned meanwhile
        assertThrows(BusinessException.class, () -> service.complete(10, byPasswordOffline(), warehouseDevice()));
        verify(movements, never()).complete(anyInt(), any());
    }

    @Test
    void aNormalDisposalStillTakesFromTheStock() {
        when(movements.movement(10)).thenReturn(movement("DESCARTE", "PENDENTE", 1, null));
        when(movements.movementItems(10)).thenReturn(List.of(item(2)));
        when(movements.now()).thenReturn(OffsetDateTime.parse("2026-11-23T17:05:00Z"));
        service.complete(10, byPasswordOffline(), warehouseDevice());
        verify(rules)
                .adjustStock(org.mockito.ArgumentMatchers.argThat(m -> m.delta() == -2 && "DESCARTE".equals(m.type())));
        verify(ppe, never()).insertTransaction(any());
        verify(movements, never()).possession(anyInt());
    }
}
