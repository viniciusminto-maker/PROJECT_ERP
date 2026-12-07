package com.projecterp.ponto.controllers;

import static com.projecterp.ponto.utils.Roles.ROLE_CLOCKING_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_CLOCKING_WRITE;
import static com.projecterp.ponto.utils.Roles.ROLE_CLOSURE_READ;
import static com.projecterp.ponto.utils.Roles.ROLE_DEVICE;

import com.projecterp.ponto.dtos.clocking.EmployeeBriefDTO;
import com.projecterp.ponto.dtos.clocking.FaceSampleDTO;
import com.projecterp.ponto.dtos.clocking.FaceSampleResultDTO;
import com.projecterp.ponto.dtos.clocking.MirrorDTO;
import com.projecterp.ponto.dtos.clocking.PunchResultDTO;
import com.projecterp.ponto.dtos.clocking.ReceiptDTO;
import com.projecterp.ponto.dtos.clocking.RecognitionDTO;
import com.projecterp.ponto.dtos.clocking.RecognizeDTO;
import com.projecterp.ponto.dtos.clocking.RegisterPunchDTO;
import com.projecterp.ponto.dtos.clocking.SyncFaceDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesResultDTO;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.services.clocking.ClockingService;
import com.projecterp.ponto.services.clocking.FaceRecognitionService;
import com.projecterp.ponto.services.clocking.MirrorService;
import com.projecterp.ponto.services.clocking.PunchReceiptService;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.annotation.Secured;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/*
 * Point routes: face recognition and the web punch (REP-P), the simple time mirror (days, day, period), the active
 * employees of the closure, the offline app sync (faces, face sample, punches) and the punch receipt. Device routes
 * (SecurityConfiguration.DEVICE_ROUTES) accept ROLE_DEVICE. Contract old -> new: docs/contrato/clocking.md.
 */
@RestController
@RequestMapping("/api")
@Log4j2
@RequiredArgsConstructor
public class ClockingController {
    private final ClockingService clockingService;
    private final FaceRecognitionService faceRecognitionService;
    private final MirrorService mirrorService;
    private final PunchReceiptService punchReceiptService;

    @Operation(summary = "Recognizes a face (web clock and the manager search of the PPE screen)")
    @PostMapping("/clocking/recognize")
    @Secured(ROLE_CLOCKING_READ)
    public RecognitionDTO recognize(@RequestBody @Valid RecognizeDTO body) {
        return faceRecognitionService.recognize(body, Credentials.current());
    }

    @Operation(summary = "Punch of the web clock by face recognition (REP-P)")
    @PostMapping("/clocking/register")
    @Secured(ROLE_CLOCKING_WRITE)
    public PunchResultDTO register(@RequestBody @Valid RegisterPunchDTO body) {
        return clockingService.registerWeb(body, Credentials.current());
    }

    @Operation(summary = "Recent days of the simple time mirror (up to 30)")
    @GetMapping("/clocking/days")
    @Secured({ROLE_CLOCKING_READ, ROLE_DEVICE})
    public List<MirrorDTO.DaySummary> days(
            @RequestParam("employeeId") @Positive(message = "Colaborador obrigatório.") int employeeId,
            @RequestParam(name = "days", defaultValue = "8") @Positive(message = "Dias inválidos.") int days) {
        return mirrorService.days(employeeId, days, Credentials.current());
    }

    @Operation(summary = "One day of the simple time mirror")
    @GetMapping("/clocking/day")
    @Secured({ROLE_CLOCKING_READ, ROLE_DEVICE})
    public MirrorDTO.DayDetail day(
            @RequestParam("employeeId") @Positive(message = "Colaborador obrigatório.") int employeeId,
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return mirrorService.day(employeeId, date, Credentials.current());
    }

    @Operation(summary = "A period of the simple time mirror")
    @GetMapping("/clocking/period")
    @Secured({ROLE_CLOCKING_READ, ROLE_DEVICE})
    public MirrorDTO.Period period(
            @RequestParam("employeeId") @Positive(message = "Colaborador obrigatório.") int employeeId,
            @RequestParam("start") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam("end") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        return mirrorService.period(employeeId, start, end, Credentials.current());
    }

    @Operation(summary = "Active employees of the caller's companies (closure screen)")
    @GetMapping("/closure/employees")
    @Secured(ROLE_CLOSURE_READ)
    public List<EmployeeBriefDTO> closureEmployees() {
        return punchReceiptService.closureEmployees(Credentials.current());
    }

    @Operation(summary = "Faces for the offline app, registered since a date")
    @GetMapping("/sync/faces")
    @Secured({ROLE_CLOCKING_READ, ROLE_DEVICE})
    public List<SyncFaceDTO> facesSince(
            @RequestParam(name = "since", required = false) @Size(max = 40, message = "Data inicial inválida.")
                    String since) {
        return faceRecognitionService.facesToSync(since, Credentials.current());
    }

    @Operation(summary = "Every face for the offline app")
    @PostMapping("/sync/faces")
    @Secured({ROLE_CLOCKING_READ, ROLE_DEVICE})
    public List<SyncFaceDTO> faces() {
        return faceRecognitionService.facesToSync((String) null, Credentials.current());
    }

    @Operation(summary = "Learns a face sample of a punch with 75%+")
    @PostMapping("/sync/faces/sample")
    @Secured({ROLE_CLOCKING_WRITE, ROLE_DEVICE})
    public FaceSampleResultDTO sample(@RequestBody @Valid FaceSampleDTO body) {
        return faceRecognitionService.learnSample(body, Credentials.current());
    }

    @Operation(summary = "Punches of the app's offline queue (each one accepted, duplicated or rejected)")
    @PostMapping("/sync/punches")
    @Secured({ROLE_CLOCKING_WRITE, ROLE_DEVICE})
    public SyncPunchesResultDTO punches(@RequestBody @Valid SyncPunchesDTO body) {
        return clockingService.syncPunches(body, Credentials.current());
    }

    @Operation(summary = "Receipt of a REP-P punch (art. 79): items and the signed PDF, only of the employee himself")
    @GetMapping("/app/receipt")
    @Secured({ROLE_CLOCKING_READ, ROLE_DEVICE})
    public ReceiptDTO receipt(
            @RequestParam("employeeId") @Positive(message = "Colaborador obrigatório.") int employeeId,
            @RequestParam("nsr") @Size(min = 1, max = 20, message = "NSR obrigatório.") String nsr,
            @RequestParam(name = "serial", required = false) @Size(max = 40, message = "Série inválida.") String serial,
            @RequestParam(name = "hash", required = false) @Size(max = 100, message = "Hash inválido.") String hash) {
        return punchReceiptService.receipt(employeeId, serial, nsr, hash, Credentials.current());
    }
}
