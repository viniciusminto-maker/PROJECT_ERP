package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_PPE_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_PPE_WRITE;
import static com.projecterp.ponto.utils.Roles.ROLE_WAREHOUSE;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.ppe.CaLookupDTO;
import com.projecterp.ponto.dtos.ppe.CaRegistryStatusDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeFileDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeSummaryDTO;
import com.projecterp.ponto.dtos.ppe.FileDTO;
import com.projecterp.ponto.dtos.ppe.InventoryCountDTO;
import com.projecterp.ponto.dtos.ppe.InventoryResultDTO;
import com.projecterp.ponto.dtos.ppe.InventoryScreenDTO;
import com.projecterp.ponto.dtos.ppe.JobTitleDTO;
import com.projecterp.ponto.dtos.ppe.ManagerDTO;
import com.projecterp.ponto.dtos.ppe.ManagerSaveDTO;
import com.projecterp.ponto.dtos.ppe.ManagerSavedDTO;
import com.projecterp.ponto.dtos.ppe.ManagerStatusDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDetailDTO;
import com.projecterp.ponto.dtos.ppe.MaterialPhotoResultDTO;
import com.projecterp.ponto.dtos.ppe.MaterialPhotoSaveDTO;
import com.projecterp.ponto.dtos.ppe.MaterialSaveDTO;
import com.projecterp.ponto.dtos.ppe.MovementCancelDTO;
import com.projecterp.ponto.dtos.ppe.MovementCompleteDTO;
import com.projecterp.ponto.dtos.ppe.MovementCompletedDTO;
import com.projecterp.ponto.dtos.ppe.MovementCreateDTO;
import com.projecterp.ponto.dtos.ppe.MovementCreatedDTO;
import com.projecterp.ponto.dtos.ppe.MovementDetailDTO;
import com.projecterp.ponto.dtos.ppe.MovementSummaryDTO;
import com.projecterp.ponto.dtos.ppe.OfflinePackageDTO;
import com.projecterp.ponto.dtos.ppe.PanelDTO;
import com.projecterp.ponto.dtos.ppe.ProfileDTO;
import com.projecterp.ponto.dtos.ppe.ProfileSaveDTO;
import com.projecterp.ponto.dtos.ppe.SettingsSaveDTO;
import com.projecterp.ponto.dtos.ppe.StockDTO;
import com.projecterp.ponto.dtos.ppe.StockEntryDTO;
import com.projecterp.ponto.dtos.ppe.SupportDTO;
import com.projecterp.ponto.dtos.ppe.TermsRequestDTO;
import com.projecterp.ponto.dtos.ppe.WarehouseSaveDTO;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.ppe.CaepiService;
import com.projecterp.ponto.services.ppe.PpeAdminService;
import com.projecterp.ponto.services.ppe.PpeCaller;
import com.projecterp.ponto.services.ppe.PpeMovementService;
import com.projecterp.ponto.services.ppe.PpeQueryService;
import com.projecterp.ponto.services.ppe.PpeReportService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/*
 * Materials and PPE in the panel (and the warehouse login of the app, X-Almox, on the warehouse routes): materials and
 * the official CA registry, profiles by job title, warehouses, settings, stock, employees, movements with the face term,
 * inventory, managers, reports and panel. Contract old -> new: docs/contrato/ppe.md. The employee and manager app is
 * PpeAppController.
 */
@RestController
@RequestMapping("/api/ppe")
@Log4j2
@RequiredArgsConstructor
public class PpeController {
    static final String PHOTO_CACHE = "private, max-age=300";

    private final PpeAdminService admin;
    private final PpeMovementService movements;
    private final PpeQueryService queries;
    private final PpeReportService reports;
    private final CaepiService caepi;

    static PpeCaller caller() {
        return PpeCaller.of(Credentials.current());
    }

    /** a file as bytes with its Content-Type, Content-Disposition and Cache-Control */
    static ResponseEntity<byte[]> file(FileDTO f) {
        return FileResponses.headers(f.contentType(), f.disposition(), f.fileName(), f.cacheControl())
                .body(f.content());
    }

    /** 201 for a new record, 200 when the offline id had already been received */
    static <T> ResponseEntity<T> created(T body, boolean duplicate) {
        return ResponseEntity.status(duplicate ? HttpStatus.OK : HttpStatus.CREATED)
                .body(body);
    }

    /* ======================================================================= official CA registry */

    @Operation(summary = "A CA of the official registry (CAEPI / MTE) and its ConsultaCA page")
    @GetMapping("/ca/{caNumber}")
    @Secured(ROLE_PPE_READ)
    public CaLookupDTO ca(@PathVariable("caNumber") @Size(max = 40, message = "CA inválido.") String caNumber) {
        return caepi.lookup(caNumber);
    }

    @Operation(summary = "Size and last download of the official CA registry")
    @GetMapping("/caRegistry/status")
    @Secured(ROLE_PPE_READ)
    public CaRegistryStatusDTO caRegistryStatus() {
        return caepi.status();
    }

    /* ======================================================================= materials */

    @Operation(summary = "Active materials (all=true: also the inactive ones) with stock and CA validity")
    @GetMapping("/materials")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public List<MaterialDTO> materials(@RequestParam(name = "all", defaultValue = "false") boolean all) {
        return admin.materials(all);
    }

    @Operation(summary = "A material, its stock per warehouse and its CA in the official registry")
    @GetMapping("/materials/{id:\\d+}")
    @Secured(ROLE_PPE_READ)
    public MaterialDetailDTO material(@PathVariable("id") int id) {
        return admin.material(id);
    }

    @Operation(summary = "The photo of a material")
    @GetMapping("/materials/{id:\\d+}/photo")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public ResponseEntity<byte[]> materialPhoto(@PathVariable("id") int id) {
        return file(admin.materialPhoto(id, false, PHOTO_CACHE));
    }

    @Operation(summary = "Creates a material")
    @PostMapping("/materials")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured({ROLE_PPE_WRITE, ROLE_WAREHOUSE})
    public SaveResultDTO createMaterial(@RequestBody @Valid MaterialSaveDTO body) {
        return admin.createMaterial(body);
    }

    @Operation(summary = "Saves a material")
    @PutMapping("/materials/{id:\\d+}")
    @Secured(ROLE_PPE_WRITE)
    public SaveResultDTO updateMaterial(@PathVariable("id") int id, @RequestBody @Valid MaterialSaveDTO body) {
        return admin.updateMaterial(id, body);
    }

    @Operation(summary = "Saves the photo of a material: ConsultaCA photo link, file or camera")
    @PostMapping("/materials/{id:\\d+}/photo")
    @Secured({ROLE_PPE_WRITE, ROLE_WAREHOUSE})
    public MaterialPhotoResultDTO saveMaterialPhoto(
            @PathVariable("id") int id, @RequestBody @Valid MaterialPhotoSaveDTO body) {
        return admin.saveMaterialPhoto(id, body);
    }

    /* ======================================================================= job titles, profiles */

    @Operation(summary = "Job titles with active employees and their materials profiles")
    @GetMapping("/jobTitles")
    @Secured(ROLE_PPE_READ)
    public List<JobTitleDTO> jobTitles() {
        return admin.jobTitles();
    }

    @Operation(summary = "Materials profiles with their materials and job titles")
    @GetMapping("/profiles")
    @Secured(ROLE_PPE_READ)
    public List<ProfileDTO> profiles() {
        return admin.profiles();
    }

    @Operation(summary = "Creates or saves a profile (the lists replace its materials and job titles)")
    @PostMapping("/profiles")
    @Secured(ROLE_PPE_WRITE)
    public SaveResultDTO saveProfile(@RequestBody @Valid ProfileSaveDTO body) {
        return admin.saveProfile(body);
    }

    /* ======================================================================= warehouses, settings, stock */

    @Operation(summary = "Warehouses, reasons, settings and the CA registry status")
    @GetMapping("/support")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public SupportDTO support() {
        return admin.support();
    }

    @Operation(summary = "Creates or saves a warehouse")
    @PostMapping("/warehouse")
    @Secured(ROLE_PPE_WRITE)
    public MessageDTO saveWarehouse(@RequestBody @Valid WarehouseSaveDTO body) {
        return admin.saveWarehouse(body);
    }

    @Operation(summary = "Saves the PPE settings (term texts, alert days, stock lock)")
    @PostMapping("/params")
    @Secured(ROLE_PPE_WRITE)
    public MessageDTO saveSettings(@RequestBody @Valid SettingsSaveDTO body) {
        return admin.saveSettings(body);
    }

    @Operation(summary = "Stock of the materials (one warehouse or all) and the last transactions")
    @GetMapping("/stock")
    @Secured(ROLE_PPE_READ)
    public StockDTO stock(
            @RequestParam(name = "warehouse", required = false) @Size(max = 200, message = "Almoxarifado inválido.")
                    String warehouse) {
        return queries.stock(warehouse);
    }

    @Operation(summary = "Stock entry or adjustment to the counted quantity")
    @PostMapping("/stock/entry")
    @Secured(ROLE_PPE_WRITE)
    public MessageDTO stockEntry(@RequestBody @Valid StockEntryDTO body) {
        return admin.stockEntry(body, caller());
    }

    /* ======================================================================= employees */

    @Operation(summary = "Active employees by name or badge (up to 40)")
    @GetMapping("/employees")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public List<EmployeeSummaryDTO> employees(
            @RequestParam(name = "q", defaultValue = "") @Size(max = 200, message = "Busca grande demais.") String q) {
        return admin.employees(q, caller());
    }

    @Operation(summary = "The PPE file of an employee")
    @GetMapping("/employees/{personId:\\d+}")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public EmployeeFileDTO employee(@PathVariable("personId") int personId) {
        return admin.employeeFile(personId, caller());
    }

    /* ======================================================================= movements */

    @Operation(summary = "Creates a movement (pending until it is confirmed with the face)")
    @PostMapping("/movements")
    @Secured({ROLE_PPE_WRITE, ROLE_WAREHOUSE})
    public ResponseEntity<MovementCreatedDTO> createMovement(@RequestBody @Valid MovementCreateDTO body) {
        MovementCreatedDTO r = movements.create(body, caller());
        return created(r, r.duplicate());
    }

    @Operation(summary = "Movements with filters (up to 500)")
    @GetMapping("/movements")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public List<MovementSummaryDTO> movements(
            @RequestParam(name = "status", required = false) PpeMovementStatus status,
            @RequestParam(name = "type", required = false) PpeMovementType type,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "q", defaultValue = "") @Size(max = 200, message = "Busca grande demais.") String q) {
        return queries.movements(new PpeQueryService.MovementFilter(status, type, from, to, q), caller());
    }

    @Operation(summary = "A movement and its items")
    @GetMapping("/movements/{id:\\d+}")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public MovementDetailDTO movement(@PathVariable("id") int id) {
        return movements.detail(id, caller());
    }

    @Operation(summary = "Cancels a pending movement")
    @PostMapping("/movements/{id:\\d+}/cancel")
    @Secured({ROLE_PPE_WRITE, ROLE_WAREHOUSE})
    public MessageDTO cancelMovement(
            @PathVariable("id") int id, @RequestBody(required = false) @Valid MovementCancelDTO body) {
        return movements.cancel(id, body == null ? null : body.reason(), caller());
    }

    @Operation(
            summary = "Completes a movement with the face or the warehouse password (or confirms a transfer arrival)")
    @PostMapping("/movements/{id:\\d+}/complete")
    @Secured({ROLE_PPE_WRITE, ROLE_WAREHOUSE})
    public MovementCompletedDTO completeMovement(
            @PathVariable("id") int id, @RequestBody @Valid MovementCompleteDTO body) {
        return movements.complete(id, body, caller());
    }

    @Operation(summary = "The term PDF of a completed movement")
    @GetMapping("/movements/{id:\\d+}/term")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public ResponseEntity<byte[]> term(@PathVariable("id") int id) {
        return file(movements.term(id, caller()));
    }

    @Operation(summary = "The terms of the movements marked: one PDF (format=pdf) or a ZIP")
    @PostMapping("/movements/terms")
    @Secured(ROLE_PPE_READ)
    public ResponseEntity<byte[]> terms(@RequestBody @Valid TermsRequestDTO body) {
        return file(movements.terms(body.idsOrEmpty(), body.format(), caller()));
    }

    /* ======================================================================= inventory */

    @Operation(summary = "The inventory screen of a warehouse (default 1)")
    @GetMapping("/inventory")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public InventoryScreenDTO inventoryScreen(
            @RequestParam(name = "warehouse", required = false) @Size(max = 200, message = "Almoxarifado inválido.")
                    String warehouse) {
        return movements.inventoryScreen(warehouse);
    }

    @Operation(summary = "Saves an inventory (the stock goes to the counted quantities)")
    @PostMapping("/inventory")
    @Secured({ROLE_PPE_WRITE, ROLE_WAREHOUSE})
    public ResponseEntity<InventoryResultDTO> inventory(@RequestBody @Valid InventoryCountDTO body) {
        InventoryResultDTO r = movements.inventory(body, caller());
        return created(r, r.duplicate());
    }

    @Operation(summary = "The inventory term PDF")
    @GetMapping("/inventory/{id:\\d+}/term")
    @Secured(ROLE_PPE_READ)
    public ResponseEntity<byte[]> inventoryTerm(@PathVariable("id") int id) {
        return file(movements.inventoryTerm(id));
    }

    /* ======================================================================= materials managers */

    @Operation(summary = "Whether the employee is a materials manager")
    @GetMapping("/managers/{personId:\\d+}")
    @Secured(ROLE_PPE_READ)
    public ManagerStatusDTO isManager(@PathVariable("personId") int personId) {
        return new ManagerStatusDTO(admin.isManager(personId));
    }

    @Operation(summary = "Makes (or stops making) the employee a materials manager")
    @PostMapping("/managers/{personId:\\d+}")
    @Secured(ROLE_PPE_WRITE)
    public ManagerSavedDTO setManager(
            @PathVariable("personId") int personId, @RequestBody(required = false) ManagerSaveDTO body) {
        return admin.setManager(personId, body != null && Boolean.TRUE.equals(body.manager()), caller());
    }

    @Operation(summary = "The materials managers")
    @GetMapping("/managers")
    @Secured(ROLE_PPE_READ)
    public List<ManagerDTO> managers() {
        return admin.managers();
    }

    /* ======================================================================= app offline, reports, panel */

    @Operation(summary = "Everything the app needs to work offline")
    @GetMapping("/offline")
    @Secured({ROLE_PPE_READ, ROLE_WAREHOUSE})
    public OfflinePackageDTO offline() {
        return queries.offlinePackage(caller());
    }

    @Operation(summary = "Report to download: panel, stock or movements, as Excel (default) or PDF (format=pdf)")
    @GetMapping("/report/{type:panel|stock|movements}")
    @Secured(ROLE_PPE_READ)
    public ResponseEntity<byte[]> report(
            @PathVariable("type") String type,
            @RequestParam(name = "format", required = false) @Size(max = 10, message = "Formato inválido.")
                    String format,
            @RequestParam(name = "scope", required = false) @Size(max = 20, message = "Escopo inválido.") String scope,
            @RequestParam(name = "warehouse", required = false) @Size(max = 200, message = "Almoxarifado inválido.")
                    String warehouse,
            @RequestParam(name = "warehouses", required = false) @Size(max = 2000, message = "Almoxarifados inválidos.")
                    String warehouses,
            @RequestParam(name = "q", required = false) @Size(max = 200, message = "Busca grande demais.") String q,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "movementType", required = false) PpeMovementType movementType,
            @RequestParam(name = "status", required = false) PpeMovementStatus status) {
        return file(reports.report(
                new PpeReportService.ReportQuery(
                        type, format, scope, warehouse, warehouses, q, from, to, movementType, status),
                caller()));
    }

    @Operation(summary = "The PPE panel")
    @GetMapping("/panel")
    @Secured(ROLE_PPE_READ)
    public PanelDTO panel() {
        return queries.panel(caller());
    }
}
