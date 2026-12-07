package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO;
import com.projecterp.ponto.dao.ppe.PpeQueryDAO;
import com.projecterp.ponto.dtos.ppe.AppCatalogItemDTO;
import com.projecterp.ponto.dtos.ppe.AppEmployeeDTO;
import com.projecterp.ponto.dtos.ppe.AppHomeDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.MonthlyDTO;
import com.projecterp.ponto.dtos.ppe.MovementSummaryDTO;
import com.projecterp.ponto.dtos.ppe.OfflineMaterialDTO;
import com.projecterp.ponto.dtos.ppe.OfflinePackageDTO;
import com.projecterp.ponto.dtos.ppe.OfflineSupportDTO;
import com.projecterp.ponto.dtos.ppe.PanelDTO;
import com.projecterp.ponto.dtos.ppe.PanelPossessionDTO;
import com.projecterp.ponto.dtos.ppe.PanelSettingsDTO;
import com.projecterp.ponto.dtos.ppe.PanelTotalsDTO;
import com.projecterp.ponto.dtos.ppe.PpeSettingsDTO;
import com.projecterp.ponto.dtos.ppe.StockDTO;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The PPE reads that also feed the reports: stock, the movements list, the panel, the offline package of the app and
 * the employee's PPE screen in the app. Company scope of the caller in every list of employees or movements.
 */
@Service
@RequiredArgsConstructor
public class PpeQueryService {
    private final PpeDAO ppe;
    private final PpeMovementDAO movements;
    private final PpeQueryDAO queries;
    private final PpeService rules;
    private final CaepiService caepi;

    /** the movements list filters (null = no filter); from/until are days (until included) */
    public record MovementFilter(
            PpeMovementStatus status, PpeMovementType type, LocalDate from, LocalDate until, String q) {}

    /* ======================================================================= stock, movements */

    /** stock of the materials (warehouse empty = all) and the last transactions */
    @Transactional(readOnly = true)
    public StockDTO stock(String warehouse) {
        String w = PpeRules.clipOrNull(warehouse, PpeRules.WAREHOUSE_CODE_MAX);
        return new StockDTO(queries.stock(w), queries.stockTransactions(w));
    }

    @Transactional(readOnly = true)
    public List<MovementSummaryDTO> movements(MovementFilter f, PpeCaller caller) {
        return queries.movements(new PpeQueryDAO.MovementFilter(
                f.status() == null ? null : f.status().dbValue(),
                f.type() == null ? null : f.type().dbValue(),
                f.from() == null ? null : startOf(f.from()),
                f.until() == null ? null : startOf(f.until().plusDays(1)),
                PpeRules.clip(f.q(), PpeRules.SEARCH_MAX),
                caller.companyIds()));
    }

    private static OffsetDateTime startOf(LocalDate day) {
        return day.atStartOfDay(Constants.ZONE).toOffsetDateTime();
    }

    /* ======================================================================= panel */

    @Transactional(readOnly = true)
    public PanelDTO panel(PpeCaller caller) {
        PpeSettingsDTO s = ppe.settings();
        int caDays = s == null ? PpeRules.DEFAULT_CA_ALERT_DAYS : s.caAlertDays();
        int replacementDays = s == null ? PpeRules.DEFAULT_REPLACEMENT_ALERT_DAYS : s.replacementAlertDays();
        List<MaterialDTO> materials = rules.materials(ppe.materials(false));
        List<MaterialDTO> withCa = materials.stream()
                .filter(m -> PpeService.notBlank(m.caNumber()))
                .toList();
        List<MaterialDTO> caExpired =
                withCa.stream().filter(MaterialDTO::caExpired).toList();
        List<MaterialDTO> caExpiring = withCa.stream()
                .filter(m -> !m.caExpired() && m.caDaysLeft() != null && m.caDaysLeft() <= caDays)
                .toList();
        List<MaterialDTO> lowStock = materials.stream()
                .filter(m -> m.controlsStock() && m.minimumStock() > 0 && m.stock() < m.minimumStock())
                .toList();
        List<PanelPossessionDTO> possession = queries.panelPossession(caller.companyIds());
        Map<Integer, MaterialDTO> byId = new HashMap<>();
        materials.forEach(m -> byId.put(m.id(), m));
        List<PanelPossessionDTO> possessionCaExpired = possession.stream()
                .filter(x -> byId.containsKey(x.materialId())
                        && byId.get(x.materialId()).caExpired())
                .toList();
        PanelTotalsDTO totals = totals(
                materials, withCa, caExpired, caExpiring, lowStock, possession, possessionCaExpired, replacementDays);
        return new PanelDTO(
                new PanelSettingsDTO(caDays, replacementDays),
                totals,
                caExpired,
                caExpiring,
                lowStock,
                possession,
                possessionCaExpired,
                monthly(),
                caepi.statusOrNull());
    }

    private PanelTotalsDTO totals(
            List<MaterialDTO> materials,
            List<MaterialDTO> withCa,
            List<MaterialDTO> caExpired,
            List<MaterialDTO> caExpiring,
            List<MaterialDTO> lowStock,
            List<PanelPossessionDTO> possession,
            List<PanelPossessionDTO> possessionCaExpired,
            int replacementDays) {
        long stock = 0, circulation = 0, pending = 0, inTransit = 0;
        for (MaterialDTO m : materials) {
            stock += m.controlsStock() ? m.stock() : 0;
            circulation += m.inCirculation();
        }
        // compared as dates, not text: a replacement far in the future is written "+29405-11-11" and would sort first
        java.time.LocalDate today = DateUtils.todayDate();
        java.time.LocalDate limit = today.plusDays(replacementDays);
        int overdue = 0, soon = 0;
        for (PanelPossessionDTO x : possession) {
            java.time.LocalDate next = replacementDate(x.nextReplacement());
            if (next == null) continue;
            if (next.isBefore(today)) overdue++;
            else if (!next.isAfter(limit)) soon++;
        }
        for (PpeQueryDAO.StatusCount c : queries.openCounts()) {
            if (PpeMovementStatus.PENDING.dbValue().equals(c.status())) pending += c.count();
            if (PpeMovementStatus.IN_TRANSIT.dbValue().equals(c.status())) inTransit += c.count();
        }
        return new PanelTotalsDTO(
                materials.size(),
                withCa.size(),
                caExpired.size(),
                caExpiring.size(),
                stock,
                circulation,
                lowStock.size(),
                overdue,
                soon,
                possessionCaExpired.size(),
                pending,
                inTransit);
    }

    /** delivered and returned quantities of this month and the 5 before, by month and type */
    private List<MonthlyDTO> monthly() {
        YearMonth first = YearMonth.now(Constants.ZONE).minusMonths(PpeRules.MONTHLY_MONTHS_BACK);
        Map<String, Integer> sums = new TreeMap<>();
        for (PpeQueryDAO.MonthlyRow r : queries.deliveriesAndReturnsSince(startOf(first.atDay(1)))) {
            String month = YearMonth.from(r.completedAt().atZoneSameInstant(Constants.ZONE))
                    .toString();
            sums.merge(month + "|" + PpeMovementType.nameOf(r.type()), r.quantity(), Integer::sum);
        }
        List<MonthlyDTO> out = new ArrayList<>();
        sums.forEach((k, v) -> out.add(new MonthlyDTO(k.substring(0, 7), k.substring(8), v)));
        return out;
    }

    /* ======================================================================= offline package */

    /** what the app needs to work WITHOUT internet (employees of the caller's companies) */
    @Transactional(readOnly = true)
    public OfflinePackageDTO offlinePackage(PpeCaller caller) {
        List<Integer> companies = caller.companyIds();
        List<OfflineMaterialDTO> materials = rules.materials(ppe.materials(false)).stream()
                .map(m -> new OfflineMaterialDTO(
                        m.id(),
                        m.code(),
                        m.description(),
                        m.type(),
                        m.caNumber(),
                        m.caValidUntil(),
                        m.caExpired(),
                        m.hasPhoto(),
                        m.replacementDays(),
                        m.controlsStock(),
                        m.stock(),
                        m.stockByWarehouse(),
                        m.inCirculation(),
                        m.caStatus(),
                        m.caManufacturer(),
                        m.caEquipment(),
                        m.photoSource()))
                .toList();
        return new OfflinePackageDTO(
                Instant.now(),
                materials,
                queries.people(companies),
                queries.profiles(),
                queries.possession(companies),
                queries.pendingDeliveries(companies),
                queries.stockRows(),
                new OfflineSupportDTO(ppe.warehouses(), ppe.reasons()));
    }

    /* ======================================================================= the employee in the app */

    /** the PPE screen of an employee (not deleted) in the app */
    @Transactional(readOnly = true)
    public AppHomeDTO appHome(Integer personId, PpeCaller caller) {
        rules.checkEmployeeAccess(caller, personId);
        PpeDAO.PersonRow p =
                personId == null || ppe.personCompany(personId, true).isEmpty() ? null : ppe.person(personId);
        if (p == null) throw new NotFoundException("Colaborador não encontrado.");
        List<AppCatalogItemDTO> catalog = rules.materials(ppe.materials(false)).stream()
                .map(m -> new AppCatalogItemDTO(
                        m.id(),
                        m.code(),
                        m.description(),
                        m.type(),
                        m.caNumber(),
                        m.caValidUntil(),
                        m.caExpired(),
                        m.caDaysLeft(),
                        m.hasPhoto(),
                        m.replacementDays(),
                        m.caStatus(),
                        m.caManufacturer(),
                        m.caEquipment(),
                        m.photoSource()))
                .toList();
        return new AppHomeDTO(
                new AppEmployeeDTO(p.personId(), p.name(), p.jobTitle()),
                ppe.isManager(personId),
                movements.possession(personId),
                ppe.personProfile(personId),
                catalog,
                movements.history(personId, true));
    }

    /** the next replacement as a date (accepts the signed years of LocalDate.toString); null when absent or invalid */
    public static java.time.LocalDate replacementDate(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return java.time.LocalDate.parse(
                    value.trim().length() > 10 && value.charAt(10) == 'T'
                            ? value.trim().substring(0, 10)
                            : value.trim());
        } catch (java.time.format.DateTimeParseException invalid) {
            return null;
        }
    }
}
