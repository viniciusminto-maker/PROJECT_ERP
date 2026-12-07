package com.projecterp.ponto.services.ppe;

import static com.projecterp.ponto.services.ppe.PpeServiceTest.caller;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO;
import com.projecterp.ponto.dtos.ppe.CaDTO;
import com.projecterp.ponto.dtos.ppe.MaterialPhotoSaveDTO;
import com.projecterp.ponto.dtos.ppe.MaterialSaveDTO;
import com.projecterp.ponto.dtos.ppe.PpeSettingsDTO;
import com.projecterp.ponto.dtos.ppe.ProfileMaterialInputDTO;
import com.projecterp.ponto.dtos.ppe.ProfileSaveDTO;
import com.projecterp.ponto.dtos.ppe.SettingsSaveDTO;
import com.projecterp.ponto.dtos.ppe.StockEntryDTO;
import com.projecterp.ponto.dtos.ppe.StockEntryItemDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The PPE registration rules (materials, profiles, settings, stock entry) without HTTP and without SQL. */
class PpeAdminServiceTest {
    private final PpeDAO ppe = mock(PpeDAO.class);
    private final PpeMovementDAO movements = mock(PpeMovementDAO.class);
    private final PpeService rules = mock(PpeService.class);
    private final CaepiService caepi = mock(CaepiService.class);
    private final PpeAdminService service = new PpeAdminService(ppe, movements, rules, caepi);

    private static MaterialSaveDTO material(String code, String description, String ca, Boolean manual) {
        return new MaterialSaveDTO(
                code,
                description,
                com.projecterp.ponto.enums.PpeMaterialType.fromApi("XYZ"),
                ca,
                manual,
                "2027-05-01",
                " FAB ",
                0,
                new BigDecimal("-1"),
                null,
                0,
                null,
                null);
    }

    @Test
    void materialNeedsCodeDescriptionAndAUniqueCode() {
        assertEquals(
                "Informe o código do material.",
                assertThrows(BusinessException.class, () -> service.materialValues(material(" ", "x", null, null), 0))
                        .getMessage());
        assertEquals(
                "Informe a descrição do material.",
                assertThrows(BusinessException.class, () -> service.materialValues(material("A", "", null, null), 0))
                        .getMessage());
        when(ppe.otherMaterialWithCode("A", 0)).thenReturn(true);
        assertEquals(
                "Já existe um material com o código A.",
                assertThrows(ConflictException.class, () -> service.materialValues(material("A", "x", null, null), 0))
                        .getMessage());
    }

    @Test
    void caOutsideTheRegistryOnlyWhenManual() {
        assertThrows(BusinessException.class, () -> service.materialValues(material("A", "luva", "0123", null), 0));
        var v = service.materialValues(material("A", "luva", "0123", true), 0);
        assertEquals("123", v.caNumber());
        assertEquals("INFORMADO", v.caStatus());
        assertEquals(LocalDate.of(2027, 5, 1), v.caValidUntil());
        assertEquals("FAB", v.caManufacturer());
        assertEquals("LUVA", v.description());
        assertEquals("EPI", v.type());
        assertNull(v.replacementDays());
        assertEquals(BigDecimal.ZERO, v.unitPrice());
        assertNull(v.caCheckedAt());
    }

    @Test
    void officialCaWinsOverWhatWasTyped() {
        when(caepi.find("123"))
                .thenReturn(new CaDTO(
                        "123", "2030-01-01", "VÁLIDO", "OFICIAL", "LUVA", "DESC", null, null, null, null, null, null));
        var v = service.materialValues(material("A", "luva", "123", null), 0);
        assertEquals(LocalDate.of(2030, 1, 1), v.caValidUntil());
        assertEquals("VÁLIDO", v.caStatus());
        assertEquals("OFICIAL", v.caManufacturer());
        assertEquals("LUVA", v.caEquipment());
        assertEquals("DESC", v.caDescription());
    }

    @Test
    void updateOfAMissingMaterialIs404() {
        when(ppe.updateMaterial(anyInt(), any())).thenReturn(false);
        assertThrows(NotFoundException.class, () -> service.updateMaterial(9, material("A", "x", null, null)));
    }

    @Test
    void photoMustBeAnImageOrAConsultaCaPhotoOfTheSameCa() {
        when(ppe.materialCa(1)).thenReturn("123");
        assertEquals(
                "Envie uma imagem JPG, PNG ou WEBP.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveMaterialPhoto(
                                        1, new MaterialPhotoSaveDTO(null, "data:text/plain;base64,AA", null)))
                        .getMessage());
        assertEquals(
                "Essa foto é do CA 999, mas o material é do CA 123.",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveMaterialPhoto(
                                        1,
                                        new MaterialPhotoSaveDTO(
                                                "https://consultaca.com/files/fotos_ca/999-1.jpg", null, null)))
                        .getMessage());
        assertThrows(
                BusinessException.class,
                () -> service.saveMaterialPhoto(
                        1, new MaterialPhotoSaveDTO("https://outro.com/files/fotos_ca/123-1.jpg", null, null)));
        assertEquals(
                "Imagem vazia ou grande demais (máx. 4 MB).",
                assertThrows(
                                BusinessException.class,
                                () -> service.saveMaterialPhoto(
                                        1, new MaterialPhotoSaveDTO(null, "data:image/png;base64,AAAA", true)))
                        .getMessage());
        when(ppe.materialCa(2)).thenReturn(null);
        assertThrows(
                NotFoundException.class,
                () -> service.saveMaterialPhoto(2, new MaterialPhotoSaveDTO(null, null, null)));
    }

    @Test
    void profileReplacesMaterialsAndJobTitles() {
        when(ppe.insertProfile("SOLD", "SOLDADOR")).thenReturn(4);
        var r = service.saveProfile(new ProfileSaveDTO(
                null,
                "SOLD",
                "soldador",
                null,
                List.of(new ProfileMaterialInputDTO(7, 0, 0), new ProfileMaterialInputDTO(null, 1, 1)),
                List.of(10, 10, 0)));
        assertEquals(4, r.id());
        verify(ppe).deleteProfileMaterials(4);
        verify(ppe).insertProfileMaterial(4, 7, 1, null);
        verify(ppe).insertProfileJobTitle(4, 10);
        when(ppe.otherProfileWithCode("SOLD", 0)).thenReturn(true);
        assertThrows(
                ConflictException.class,
                () -> service.saveProfile(new ProfileSaveDTO(null, "SOLD", "x", null, null, null)));
    }

    @Test
    void settingsKeepTheRangesAndEmptyTextGoesBackToTheDefault() {
        service.saveSettings(new SettingsSaveDTO(" ", "Devolvi", null, null, 999, -4, null));
        verify(ppe).saveSettings(new PpeSettingsDTO(null, "Devolvi", null, null, 365, 0, false));
    }

    @Test
    void stockEntryAndAdjustment() {
        when(ppe.warehouseName("1", false)).thenReturn("CENTRAL");
        var r = service.stockEntry(
                new StockEntryDTO("1", null, List.of(new StockEntryItemDTO(7, 5, new BigDecimal("2.30"))), null),
                caller(null, false, Set.of()));
        assertEquals("Entrada de 1 item(ns) no estoque.", r.message());
        verify(rules).adjustStock(new PpeService.StockMove(7, "1", 5, "ENTRADA", "almox", null, null, null, false));
        verify(ppe).setUnitPrice(7, new BigDecimal("2.30"));

        when(ppe.stockQuantity("1", 7, false)).thenReturn(5);
        service.stockEntry(
                new StockEntryDTO("1", true, List.of(new StockEntryItemDTO(7, 5, null)), null),
                caller(null, false, Set.of()));
        verify(rules, never())
                .adjustStock(new PpeService.StockMove(
                        7, "1", 0, "AJUSTE", "almox", null, "Inventário: 5 -> 5", null, false));
        assertEquals(
                "Informe a quantidade contada de pelo menos um item.",
                assertThrows(
                                BusinessException.class,
                                () -> service.stockEntry(
                                        new StockEntryDTO("1", true, List.of(), null), caller(null, false, Set.of())))
                        .getMessage());
        when(ppe.warehouseName("X", false)).thenReturn(null);
        assertThrows(
                BusinessException.class,
                () -> service.stockEntry(new StockEntryDTO("X", null, null, null), caller(null, false, Set.of())));
    }

    @Test
    void employeeOfAnotherCompanyIsNotFound() {
        when(ppe.person(5)).thenReturn(new PpeDAO.PersonRow(5, "JOSE", 1L, null, null, "B", 2));
        assertThrows(NotFoundException.class, () -> service.employeeFile(5, caller(List.of(1), false, Set.of())));
    }
}
