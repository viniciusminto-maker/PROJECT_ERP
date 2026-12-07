package com.projecterp.ponto.services.clocking;

import com.projecterp.ponto.dao.calculation.CalculationRoutinesDAO;
import com.projecterp.ponto.dao.clocking.ClockingDAO;
import com.projecterp.ponto.dao.clocking.ClockingDAO.PunchPersonRow;
import com.projecterp.ponto.dao.clocking.ClockingDAO.RecentPunchRow;
import com.projecterp.ponto.dtos.clocking.Nr1ReadingDTO;
import com.projecterp.ponto.dtos.clocking.PunchResultDTO;
import com.projecterp.ponto.dtos.clocking.RawPunchDTO;
import com.projecterp.ponto.dtos.clocking.RegisterPunchDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesDTO;
import com.projecterp.ponto.dtos.clocking.SyncPunchesDTO.AppPunch;
import com.projecterp.ponto.dtos.clocking.SyncPunchesResultDTO;
import com.projecterp.ponto.dtos.fiscal.ReceiptDataDTO;
import com.projecterp.ponto.exceptions.ClientErrors;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.AfdLayout;
import com.projecterp.ponto.model.PunchTimeRules;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.fiscal.ArpRecordService;
import com.projecterp.ponto.services.fiscal.ArpRecordService.Establishment;
import com.projecterp.ponto.services.fiscal.ReceiptService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.Constants;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/*
 * Writes a punch of the REP-P (web clock and app) as a clock does, in TWO steps so no record is lost and the NSR is
 * not held:
 *   1) saveRaw (short transaction, with the NSR lock of the series): NSR from the database, raw record (hs_tb_01311)
 *      and the ARP of the REP-P. It commits right away: the legal punch is saved.
 *   2) process (another transaction): import into the punches (calculo_010) and align + compute the day, each in a
 *      savepoint. When it fails the punch stays saved (dt_status_import = false) and enters the next recalculation.
 * The punch queue of the tenant (PunchQueue) keeps the pool from running out at the peak.
 */
@Service
@Slf4j
public class ClockingService {
    static final String WEB_SERIAL = "WEB";
    static final String APP_SERIAL = "APK";
    static final String APP_SERIAL_PREFIX = "APK:";
    static final String WEB_MANUFACTURER = "WEB-FACE";
    static final String WEB_MODEL = "Reconhecimento Facial";
    static final String APP_MANUFACTURER = "Android";
    static final String WEB_SOURCE = "WEB";

    static final String NO_COMPANY_DOC_WARNING =
            "Empresa sem CNPJ/CPF no cadastro: a batida foi gravada, mas não entra no AFD do REP-P.";
    static final String NO_CPF_REPP_WARNING =
            "Colaborador sem CPF no cadastro: a batida foi gravada, mas não entra no AFD do REP-P.";
    static final String NO_CPF_AFD_WARNING =
            "Colaborador sem CPF no cadastro: a batida foi gravada, mas não sai no AFD até o CPF ser informado.";

    /** a CPF field with 12 digits is a double bond (bond number + CPF): the PIS is not sent */
    private static final int DOUBLE_BOND_CPF_LENGTH = 12;

    private static final int MAX_LATITUDE = 90;
    private static final int MAX_LONGITUDE = 180;

    private final ClockingDAO clocking;
    private final ArpRecordService arp;
    private final ReceiptService receipts;
    private final CalculationRoutinesDAO engine;
    private final CompanyScopeService scope;
    private final FaceLearningPort faces;
    private final PunchQueue queue;
    private final TransactionTemplate newTransaction;
    private final TransactionTemplate savepoint;

    public ClockingService(
            ClockingDAO clocking,
            ArpRecordService arp,
            ReceiptService receipts,
            CalculationRoutinesDAO engine,
            CompanyScopeService scope,
            FaceLearningPort faces,
            PunchQueue queue,
            PlatformTransactionManager transactionManager) {
        this.clocking = clocking;
        this.arp = arp;
        this.receipts = receipts;
        this.engine = engine;
        this.scope = scope;
        this.faces = faces;
        this.queue = queue;
        this.newTransaction = new TransactionTemplate(transactionManager);
        this.newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.savepoint = new TransactionTemplate(transactionManager);
        this.savepoint.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
    }

    /** what step 1 needs: who, series, device data, time (null = now), collector, offline */
    record RawRequest(
            int employeeId,
            String serial,
            String manufacturer,
            String model,
            LocalDateTime punchTime,
            String collector,
            boolean offline) {}

    /** step 1 result, the input of step 2 */
    record SavedPunch(
            RawPunchDTO punch,
            String nsr,
            String serial,
            String warning,
            boolean duplicate,
            int employeeId,
            String cpf,
            Long pis) {}

    /* ------------------------------------------------------------------ web clock */

    /** POST /api/clocking/register: punch by face recognition on the web, in the tenant's queue */
    public PunchResultDTO registerWeb(RegisterPunchDTO body, CredentialsDTO who) {
        int employeeId = body.employeeId();
        scope.checkPerson(who, employeeId);
        ClockingDAO.PersonRow person = clocking.person(employeeId);
        if (person == null) throw new NotFoundException("não encontrada");
        Semaphore turn = queue.enter(who.tenant());
        try {
            String manufacturer = body.source() == null || body.source().isEmpty() ? WEB_MANUFACTURER : body.source();
            SavedPunch saved = inNewTransaction(() -> saveRaw(new RawRequest(
                    employeeId, WEB_SERIAL, manufacturer, WEB_MODEL, null, ArpRecordService.WEB_COLLECTOR, false)));
            String warning = processLater(saved);
            String nr1Serial = "WEB:" + (saved.nsr() != null ? saved.nsr() : employeeId);
            Nr1ReadingDTO nr1 = faces.saveNr1(nr1Serial, employeeId, punchTimeOf(saved), body.face(), WEB_SOURCE);
            return new PunchResultDTO(
                    saved.punch(),
                    new PunchResultDTO.Employee(employeeId, person.name()),
                    warning,
                    nr1,
                    receiptOf(saved.punch() == null ? null : saved.punch().serial(), saved.nsr()));
        } finally {
            turn.release();
        }
    }

    /* ------------------------------------------------------------------ app queue */

    /** POST /api/sync/punches: the punches of the app queue, each in its own short transaction */
    public SyncPunchesResultDTO syncPunches(SyncPunchesDTO body, CredentialsDTO who) {
        Map<String, String> accepted = new LinkedHashMap<>(), rejected = new LinkedHashMap<>();
        Map<String, ReceiptDataDTO> receiptsOut = new LinkedHashMap<>();
        List<String> duplicates = new ArrayList<>();
        for (AppPunch p : body.punches() == null ? List.<AppPunch>of() : body.punches()) {
            String localId = p == null || p.localId() == null ? "" : p.localId().trim();
            if (localId.isEmpty()) continue;
            try {
                syncOne(p, localId, who, accepted, rejected, receiptsOut, duplicates);
            } catch (RuntimeException e) {
                rejected.put(localId, ClientErrors.message("sync/punches " + localId, e));
            }
        }
        return new SyncPunchesResultDTO(accepted, duplicates, rejected, receiptsOut);
    }

    private void syncOne(
            AppPunch p,
            String localId,
            CredentialsDTO who,
            Map<String, String> accepted,
            Map<String, String> rejected,
            Map<String, ReceiptDataDTO> receiptsOut,
            List<String> duplicates) {
        String appSerial = APP_SERIAL_PREFIX + localId;
        LocalDateTime punchTime = PunchTimeRules.parse(p.punchTime(), Constants.ZONE);
        ClockingDAO.AppPunchRow dup = clocking.appPunchBySerial(appSerial);
        if (dup != null) {
            acceptDuplicate(p, localId, appSerial, punchTime, dup, accepted, receiptsOut, duplicates);
            return;
        }
        String refused = refusal(p, punchTime, who);
        if (refused != null) {
            rejected.put(localId, refused);
            return;
        }
        int employeeId = p.employeeId();
        Semaphore turn = queue.enter(who.tenant());
        try {
            boolean offline = PunchTimeRules.offline(
                    p.offline(), punchTime, LocalDateTime.now(Constants.ZONE), Constants.OFFLINE_LIMIT_MS);
            SavedPunch saved = inNewTransaction(() -> {
                SavedPunch s = saveRaw(new RawRequest(
                        employeeId,
                        APP_SERIAL,
                        APP_MANUFACTURER,
                        appSerial,
                        punchTime,
                        ArpRecordService.APP_COLLECTOR,
                        offline));
                saveLocation(p, appSerial, employeeId, s);
                return s;
            });
            accepted.put(localId, saved.nsr());
            processLater(saved);
            ReceiptDataDTO r = receiptOf(saved.serial(), saved.nsr());
            if (r != null) receiptsOut.put(localId, r);
            if (p.face() != null) {
                LocalDateTime when = punchTimeOf(saved) != null ? punchTimeOf(saved) : punchTime;
                faces.saveNr1(appSerial, employeeId, when, p.face(), APP_SERIAL);
            }
        } catch (RuntimeException e) {
            rejected.put(localId, ClientErrors.message("sync/punches " + localId, e));
        } finally {
            turn.release();
        }
    }

    /** a punch already received: NR-1 again when it came with the face, NSR and receipt as before */
    private void acceptDuplicate(
            AppPunch p,
            String localId,
            String appSerial,
            LocalDateTime punchTime,
            ClockingDAO.AppPunchRow dup,
            Map<String, String> accepted,
            Map<String, ReceiptDataDTO> receiptsOut,
            List<String> duplicates) {
        if (p.face() != null && p.employeeId() != null)
            faces.saveNr1(appSerial, p.employeeId(), punchTime, p.face(), APP_SERIAL);
        accepted.put(localId, dup.nsr());
        duplicates.add(localId);
        ReceiptDataDTO r = receiptOf(dup.serial(), dup.nsr());
        if (r != null) receiptsOut.put(localId, r);
    }

    /** why the app punch cannot enter: time outside the window, unknown employee, employee of another company */
    private String refusal(AppPunch p, LocalDateTime punchTime, CredentialsDTO who) {
        if (p.punchTime() != null && !p.punchTime().isBlank()) {
            String problem = PunchTimeRules.outsideWindow(punchTime, LocalDateTime.now(Constants.ZONE));
            if (problem != null) return problem;
        }
        ClockingDAO.PersonRow person = p.employeeId() == null ? null : clocking.person(p.employeeId());
        if (person == null) return "colaborador não encontrado";
        // the device scope holds for EACH punch of the list: a device of company A never writes a punch of company B
        if (who.companyIds() != null && !who.companyIds().contains(person.companyId()))
            return "colaborador fora das empresas deste aparelho";
        return null;
    }

    private void saveLocation(AppPunch p, String appSerial, int employeeId, SavedPunch saved) {
        SyncPunchesDTO.Geo geo = p.geo();
        if (geo == null || geo.lat() == null || geo.lng() == null) return;
        double lat = geo.lat(), lng = geo.lng();
        if (!Double.isFinite(lat)
                || !Double.isFinite(lng)
                || Math.abs(lat) > MAX_LATITUDE
                || Math.abs(lng) > MAX_LONGITUDE) return;
        Double accuracy = geo.accuracy() != null && Double.isFinite(geo.accuracy()) ? geo.accuracy() : null;
        clocking.insertLocation(appSerial, employeeId, punchTimeOf(saved), lat, lng, accuracy);
    }

    /* ------------------------------------------------------------------ step 1: the legal punch */

    /** locks the series, takes the NSR from the database and writes the raw record (+ the ARP of the REP-P) */
    SavedPunch saveRaw(RawRequest in) {
        PunchPersonRow person = clocking.punchPerson(in.employeeId());
        if (person == null) throw new NotFoundException("Colaborador não encontrado.");
        String cpf = person.cpf().isEmpty()
                ? null
                : person.cpf()
                        .substring(
                                0, Math.min(DOUBLE_BOND_CPF_LENGTH, person.cpf().length()));
        Long pis =
                person.doubleBond() && person.cpf().length() == DOUBLE_BOND_CPF_LENGTH ? null : nonZero(person.pis());
        Establishment est = arp.establishmentOf(in.employeeId());
        String warning = est == null ? NO_COMPANY_DOC_WARNING : cpf == null ? NO_CPF_REPP_WARNING : null;
        if (cpf == null) est = null;
        String serial = est != null ? est.serial() : in.serial();
        clocking.lockSerial(serial);
        LocalDateTime at = in.punchTime() != null ? in.punchTime() : clocking.now();
        RecentPunchRow recent = clocking.recentPunch(in.employeeId(), serial, at);
        if (recent != null) return duplicate(recent, in, cpf, pis);
        String nsr;
        LocalDateTime recordedAt = null;
        if (est != null) {
            ArpRecordService.ArpPunch a = arp.registerPunch(new ArpRecordService.PunchInput(
                    est, cpf, person.name(), at, in.collector(), in.offline(), null, null, false));
            nsr = a.nsr();
            recordedAt = a.recordedAt();
        } else nsr = AfdLayout.leftZeros(Long.toString(clocking.nextNsr(serial)), 9);
        RawPunchDTO raw = clocking.insertRaw(nsr, serial, pis, cpf, at, in.manufacturer(), in.model(), recordedAt);
        return new SavedPunch(raw, nsr, serial, warning, false, in.employeeId(), cpf, pis);
    }

    private static SavedPunch duplicate(RecentPunchRow recent, RawRequest in, String cpf, Long pis) {
        String warning = "Batida já registrada há " + Math.abs(recent.seconds()) + " segundo(s); não foi duplicada.";
        return new SavedPunch(
                recent.punch(),
                recent.punch().nsr(),
                recent.punch().serial(),
                warning,
                true,
                in.employeeId(),
                cpf,
                pis);
    }

    /* ------------------------------------------------------------------ step 2: punches and the day */

    /** step 2 in its own transaction; on failure the punch is already saved and enters the next recalculation */
    String processLater(SavedPunch saved) {
        if (saved.duplicate()) return saved.warning();
        try {
            return inNewTransaction(() -> process(saved));
        } catch (RuntimeException e) {
            log.warn(
                    "[punch] {}/{} saved; the day calculation was left to the recalculation: {}",
                    saved.serial(),
                    saved.nsr(),
                    ExUtils.formatEx(e));
            return saved.warning();
        }
    }

    /** imports into the punches (calculo_010), or inserts the punch, and aligns + computes the day before and the day */
    String process(SavedPunch saved) {
        LocalDateTime at = punchTimeOf(saved);
        String warning = saved.warning();
        if (saved.cpf() != null || saved.pis() != null)
            engine.importRaw(saved.employeeId(), at.toLocalDate().minusDays(1).atStartOfDay(), at);
        if (!clocking.imported(saved.employeeId(), saved.serial(), saved.nsr())) {
            clocking.insertPunch(saved.employeeId(), saved.nsr(), saved.serial(), at);
            if (saved.cpf() == null) warning = NO_CPF_AFD_WARNING;
        }
        calculateDay(saved.employeeId(), at);
        return warning;
    }

    /** the day of the punch already CALCULATED (hours and events, keeping the allowances), each step in a savepoint */
    private void calculateDay(int employeeId, LocalDateTime at) {
        if (!engine.routineExists(CalculationRoutinesDAO.ALIGN)) return;
        LocalDateTime dayBefore = at.toLocalDate().minusDays(1).atStartOfDay();
        LocalDateTime endOfDay = at.toLocalDate().atTime(LocalTime.of(23, 59, 59));
        inSavepoint("alignment", () -> engine.align(employeeId, dayBefore, endOfDay));
        if (engine.routineExists(CalculationRoutinesDAO.COMPUTE))
            inSavepoint(
                    "day calculation",
                    () -> engine.compute(employeeId, dayBefore, at.toLocalDate().atStartOfDay(), true));
    }

    /* ------------------------------------------------------------------ helpers */

    /** the receipt items (art. 79) of a REP-P punch; null outside the REP-P or on failure (the punch is saved) */
    private ReceiptDataDTO receiptOf(String serial, String nsr) {
        try {
            return receipts.data(serial, nsr);
        } catch (RuntimeException e) {
            log.warn("[punch] receipt {}/{}: {}", serial, nsr, ExUtils.formatEx(e));
            return null;
        }
    }

    private static LocalDateTime punchTimeOf(SavedPunch saved) {
        return saved.punch() == null ? null : saved.punch().punchTime();
    }

    private <T> T inNewTransaction(Supplier<T> work) {
        return newTransaction.execute(status -> work.get());
    }

    private void inSavepoint(String step, Runnable work) {
        try {
            savepoint.executeWithoutResult(status -> work.run());
        } catch (RuntimeException e) {
            log.warn("[punch] {}: {}", step, ExUtils.formatEx(e));
        }
    }

    private static Long nonZero(Long v) {
        return v == null || v == 0 ? null : v;
    }

    /** the message of an expected refusal; anything else is logged and answered with a reference */
}
