package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.controllers.PpeController.caller;
import static com.projecterp.ponto.controllers.PpeController.created;
import static com.projecterp.ponto.controllers.PpeController.file;
import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;
import static com.projecterp.ponto.utils.Roles.ROLE_PPE_APP;

import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.ppe.AppHomeDTO;
import com.projecterp.ponto.dtos.ppe.AppRequestDTO;
import com.projecterp.ponto.dtos.ppe.AppTermDTO;
import com.projecterp.ponto.dtos.ppe.CaLookupDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeFileDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeSummaryDTO;
import com.projecterp.ponto.dtos.ppe.InventoryCountDTO;
import com.projecterp.ponto.dtos.ppe.InventoryResultDTO;
import com.projecterp.ponto.dtos.ppe.InventoryScreenDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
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
import com.projecterp.ponto.dtos.ppe.SupportDTO;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.services.ppe.CaepiService;
import com.projecterp.ponto.services.ppe.PpeAdminService;
import com.projecterp.ponto.services.ppe.PpeCaller;
import com.projecterp.ponto.services.ppe.PpeMovementService;
import com.projecterp.ponto.services.ppe.PpeQueryService;
import com.projecterp.ponto.services.ppe.PpeService;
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
 * PPE in the app: the employee's screen (what they hold, the catalog, their terms and requests) and the MANAGER mode
 * (/manager/**): a materials manager (managerId, marked in Registrations > People) uses the warehouse from the app; what
 * is written carries "gestor <name>" as the login, as before. Contract: docs/contrato/ppe.md.
 */
@RestController
@RequestMapping("/api/app/ppe")
@Log4j2
@RequiredArgsConstructor
public class PpeAppController {
    static final String PHOTO_CACHE = "private, max-age=3600";

    private final PpeAdminService admin;
    private final PpeMovementService movements;
    private final PpeQueryService queries;
    private final PpeService rules;
    private final CaepiService caepi;

    /** the caller as the materials manager of the app; 403 when managerId is not one */
    private PpeCaller manager(Integer managerId) {
        return rules.asManager(caller(), managerId);
    }

    /* ======================================================================= the employee */

    @Operation(summary = "The PPE screen of the employee: what they hold, profile, catalog and requests")
    @GetMapping
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public AppHomeDTO home(@RequestParam(name = "personId", required = false) Integer personId) {
        return queries.appHome(personId, caller());
    }

    @Operation(summary = "The term of a completed movement of the employee (PDF in base64)")
    @GetMapping("/term/{id:\\d+}")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public AppTermDTO term(
            @PathVariable("id") int id, @RequestParam(name = "personId", required = false) Integer personId) {
        return movements.appTerm(id, personId, caller());
    }

    @Operation(summary = "The photo of an active material")
    @GetMapping("/photo/{id:\\d+}")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public ResponseEntity<byte[]> photo(@PathVariable("id") int id) {
        return file(admin.materialPhoto(id, true, PHOTO_CACHE));
    }

    @Operation(summary = "A request made by a materials manager (pending until the warehouse delivers it)")
    @PostMapping("/request")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public MovementCreatedDTO request(@RequestBody @Valid AppRequestDTO body) {
        return movements.appRequest(body, caller());
    }

    /* ======================================================================= manager mode */

    @Operation(summary = "Manager: pending deliveries (requests)")
    @GetMapping("/manager/pending")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public List<MovementSummaryDTO> pending(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "q", defaultValue = "") @Size(max = 200, message = "Busca grande demais.") String q) {
        return queries.movements(
                new PpeQueryService.MovementFilter(PpeMovementStatus.PENDING, PpeMovementType.DELIVERY, from, to, q),
                manager(managerId));
    }

    @Operation(summary = "Manager: employees by name or badge")
    @GetMapping("/manager/employees")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public List<EmployeeSummaryDTO> employees(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestParam(name = "q", defaultValue = "") @Size(max = 200, message = "Busca grande demais.") String q) {
        return admin.employees(q, manager(managerId));
    }

    @Operation(summary = "Manager: the PPE file of an employee")
    @GetMapping("/manager/employees/{personId:\\d+}")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public EmployeeFileDTO employee(
            @PathVariable("personId") int personId,
            @RequestParam(name = "managerId", required = false) Integer managerId) {
        return admin.employeeFile(personId, manager(managerId));
    }

    @Operation(summary = "Manager: active materials")
    @GetMapping("/manager/materials")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public List<MaterialDTO> materials(@RequestParam(name = "managerId", required = false) Integer managerId) {
        manager(managerId);
        return admin.materials(false);
    }

    @Operation(summary = "Manager: creates a delivery, a return or a disposal (the manager is the one responsible)")
    @PostMapping("/manager/movements")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public ResponseEntity<MovementCreatedDTO> createMovement(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody @Valid MovementCreateDTO body) {
        PpeCaller m = manager(managerId);
        // a disposal from the warehouse stock is the manager's; one of an item WITH the employee keeps that employee
        MovementCreateDTO b = body.type() == PpeMovementType.DISPOSAL
                ? body.disposalFromEmployee() ? body : body.withPerson(managerId)
                : body.type() == PpeMovementType.RETURN ? body : body.withType(PpeMovementType.DELIVERY);
        MovementCreatedDTO r = movements.create(b, m);
        return created(r, r.duplicate());
    }

    @Operation(summary = "Manager: warehouses, reasons and settings")
    @GetMapping("/manager/support")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public SupportDTO support(@RequestParam(name = "managerId", required = false) Integer managerId) {
        manager(managerId);
        return admin.support();
    }

    @Operation(summary = "Manager: cancels a pending movement")
    @PostMapping("/manager/movements/{id:\\d+}/cancel")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public MessageDTO cancelMovement(
            @PathVariable("id") int id,
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody(required = false) @Valid MovementCancelDTO body) {
        return movements.cancel(id, body == null ? null : body.reason(), manager(managerId));
    }

    @Operation(summary = "Manager: the inventory screen of a warehouse")
    @GetMapping("/manager/inventory")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public InventoryScreenDTO inventoryScreen(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestParam(name = "warehouse", required = false) @Size(max = 200, message = "Almoxarifado inválido.")
                    String warehouse) {
        manager(managerId);
        return movements.inventoryScreen(warehouse);
    }

    @Operation(summary = "Manager: the PPE panel")
    @GetMapping("/manager/panel")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public PanelDTO panel(@RequestParam(name = "managerId", required = false) Integer managerId) {
        return queries.panel(manager(managerId));
    }

    @Operation(summary = "Manager: everything the app needs to work offline")
    @GetMapping("/manager/offline")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public OfflinePackageDTO offline(@RequestParam(name = "managerId", required = false) Integer managerId) {
        return queries.offlinePackage(manager(managerId));
    }

    @Operation(summary = "Manager: movements with filters")
    @GetMapping("/manager/movements")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public List<MovementSummaryDTO> movements(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestParam(name = "status", required = false) PpeMovementStatus status,
            @RequestParam(name = "type", required = false) PpeMovementType type,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(name = "q", defaultValue = "") @Size(max = 200, message = "Busca grande demais.") String q) {
        return queries.movements(new PpeQueryService.MovementFilter(status, type, from, to, q), manager(managerId));
    }

    @Operation(summary = "Manager: a movement and its items (to choose the stock at delivery)")
    @GetMapping("/manager/movements/{id:\\d+}")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public MovementDetailDTO movement(
            @PathVariable("id") int id, @RequestParam(name = "managerId", required = false) Integer managerId) {
        return movements.detail(id, manager(managerId));
    }

    @Operation(summary = "Manager: the term PDF of a completed movement")
    @GetMapping("/manager/movements/{id:\\d+}/term")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public ResponseEntity<byte[]> movementTerm(
            @PathVariable("id") int id, @RequestParam(name = "managerId", required = false) Integer managerId) {
        return file(movements.term(id, manager(managerId)));
    }

    @Operation(summary = "Manager: the inventory term PDF")
    @GetMapping("/manager/inventory/{id:\\d+}/term")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public ResponseEntity<byte[]> inventoryTerm(
            @PathVariable("id") int id, @RequestParam(name = "managerId", required = false) Integer managerId) {
        manager(managerId);
        return file(movements.inventoryTerm(id));
    }

    @Operation(summary = "Manager: a CA of the official registry")
    @GetMapping("/manager/ca/{caNumber}")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public CaLookupDTO ca(
            @PathVariable("caNumber") @Size(max = 40, message = "CA inválido.") String caNumber,
            @RequestParam(name = "managerId", required = false) Integer managerId) {
        manager(managerId);
        return caepi.lookup(caNumber);
    }

    @Operation(summary = "Manager: creates a material")
    @PostMapping("/manager/materials")
    @ResponseStatus(HttpStatus.CREATED)
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public SaveResultDTO createMaterial(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody @Valid MaterialSaveDTO body) {
        manager(managerId);
        return admin.createMaterial(body);
    }

    @Operation(summary = "Manager: saves a material")
    @PutMapping("/manager/materials/{id:\\d+}")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public SaveResultDTO updateMaterial(
            @PathVariable("id") int id,
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody @Valid MaterialSaveDTO body) {
        manager(managerId);
        return admin.updateMaterial(id, body);
    }

    @Operation(summary = "Manager: saves the photo of a material")
    @PostMapping("/manager/materials/{id:\\d+}/photo")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public MaterialPhotoResultDTO saveMaterialPhoto(
            @PathVariable("id") int id,
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody @Valid MaterialPhotoSaveDTO body) {
        manager(managerId);
        return admin.saveMaterialPhoto(id, body);
    }

    @Operation(summary = "Manager: saves an inventory")
    @PostMapping("/manager/inventory")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public ResponseEntity<InventoryResultDTO> inventory(
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody @Valid InventoryCountDTO body) {
        InventoryResultDTO r = movements.inventory(body, manager(managerId));
        return created(r, r.duplicate());
    }

    @Operation(summary = "Manager: completes a movement with the face (no password mode in the app)")
    @PostMapping("/manager/movements/{id:\\d+}/complete")
    @Secured({ROLE_PPE_APP, ROLE_DEVICE})
    public MovementCompletedDTO completeMovement(
            @PathVariable("id") int id,
            @RequestParam(name = "managerId", required = false) Integer managerId,
            @RequestBody @Valid MovementCompleteDTO body) {
        return movements.complete(id, body.faceOnly(), manager(managerId));
    }
}
