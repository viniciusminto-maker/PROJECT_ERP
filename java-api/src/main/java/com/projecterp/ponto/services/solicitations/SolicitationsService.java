package com.projecterp.ponto.services.solicitations;

import com.projecterp.ponto.dao.solicitations.SolicitationsDAO;
import com.projecterp.ponto.dao.solicitations.SolicitationsDAO.SolicitationRow;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.solicitations.PendingCountDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationApproveDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationCreatedDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationListDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationPhotoDTO;
import com.projecterp.ponto.dtos.solicitations.SolicitationRequestDTO;
import com.projecterp.ponto.dtos.timesheet.AllowanceDTO;
import com.projecterp.ponto.dtos.timesheet.IncludeBatchDTO;
import com.projecterp.ponto.dtos.timesheet.PunchHourDTO;
import com.projecterp.ponto.dtos.timesheet.TimesheetResultDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.Solicitation;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.services.timesheet.TimesheetService;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * The app solicitations: the employee asks in the app (forgotten punch, allowance, medical certificate with a photo),
 * HR approves (applied by the timesheet, in the same transaction) or rejects. The rules are in model/Solicitation; the
 * domain refusals become 422 (409 for a duplicated request). Company scope: HR only sees requests of employees of its
 * companies; a device only reaches the employees its X-Colaborador credential covers.
 */
@Service
@RequiredArgsConstructor
public class SolicitationsService {
    public static final String SENT = "Pedido enviado ao RH. Você acompanha a resposta aqui no Espelho.";
    public static final String ALREADY_ANSWERED = "Esse pedido já foi respondido.";
    /** a stored type outside the known values: nothing is applied */
    public static final String UNKNOWN_TYPE = "Tipo de pedido desconhecido: fale com o suporte.";
    /** status filter of the HR list that brings every status */
    public static final String ALL = "ALL";

    private final SolicitationsDAO repo;
    private final TimesheetService timesheet;
    private final CompanyScopeService scope;

    /* ------------------------------------------------------------------ employee (app) */

    @Transactional
    public SolicitationCreatedDTO request(SolicitationRequestDTO b, LocalDate today, CredentialsDTO who) {
        long person = b.employeeId() == null ? 0 : b.employeeId();
        requireOwnEmployee(b.employeeId(), who);
        Solicitation.NewSolicitation n = rule(() -> Solicitation.validate(
                person,
                b.type() == null ? "" : b.type(),
                date(b.day(), "o dia"),
                until(b),
                b.hours(),
                b.reason(),
                photo(b.photo()),
                b.eventId() != null && b.eventId() > 0 ? b.eventId().longValue() : null,
                today));
        if (!repo.activeEmployee((int) n.person())) throw new BusinessException("Colaborador não encontrado.");
        String eventDescription = null;
        if (n.event() != null) {
            eventDescription = repo.eventDescription(n.event().intValue());
            if (eventDescription == null) throw new BusinessException("Evento não encontrado: escolha de novo.");
        }
        if (repo.samePendingExists((int) n.person(), n.type(), n.day())) throw duplicate();
        return new SolicitationCreatedDTO(repo.insert(n, eventDescription), SENT);
    }

    @Transactional(readOnly = true)
    public List<SolicitationDTO> ofEmployee(Integer employeeId, CredentialsDTO who) {
        if (employeeId == null || employeeId <= 0) throw new BusinessException("Colaborador não informado.");
        requireOwnEmployee(employeeId, who);
        return repo.ofEmployee(employeeId);
    }

    @Transactional
    public MessageDTO cancel(long id, Integer employeeId, CredentialsDTO who) {
        requireOwnEmployee(employeeId, who);
        if (employeeId == null || !repo.cancelByEmployee(id, employeeId))
            throw new BusinessException("Esse pedido já foi respondido pelo RH.");
        return new MessageDTO("Pedido cancelado.");
    }

    /* ------------------------------------------------------------------ HR (panel) */

    @Transactional(readOnly = true)
    public SolicitationListDTO list(String status, String search, CredentialsDTO who) {
        String st = status == null || status.isBlank()
                ? Solicitation.Status.PENDING.name()
                : status.trim().toUpperCase(Locale.ROOT);
        return new SolicitationListDTO(
                repo.pending(who.companyIds()),
                repo.list(ALL.equals(st) ? null : st, search == null ? "" : search.trim(), who.companyIds()));
    }

    /** only the number of pending requests of the companies the caller reaches */
    @Transactional(readOnly = true)
    public PendingCountDTO pendingCount(CredentialsDTO who) {
        return new PendingCountDTO(repo.pending(who.companyIds()));
    }

    @Transactional(readOnly = true)
    public SolicitationPhotoDTO photo(long id, CredentialsDTO who) {
        ofCompany(id, who);
        Solicitation.Photo p = repo.photo(id);
        if (p == null) throw new NotFoundException("Sem foto.");
        return new SolicitationPhotoDTO(p.bytes(), p.type());
    }

    @Transactional
    public MessageDTO reject(long id, String answer, CredentialsDTO who) {
        String reason = rule(() -> Solicitation.rejectionReason(answer));
        ofCompany(id, who);
        if (!repo.reject(id, reason, who.login())) throw new BusinessException(ALREADY_ANSWERED);
        return new MessageDTO("Pedido recusado: o colaborador vê o motivo no app.");
    }

    /*
     * Approves by applying it in the timesheet, all in one transaction: reserves the request (two HR users at once:
     * the second one waits for the row and finds it answered), applies it and marks it approved. When the timesheet
     * refuses or any step fails, nothing is kept and the request stays pending.
     */
    @Transactional
    public MessageDTO approve(long id, SolicitationApproveDTO a, CredentialsDTO who) {
        SolicitationRow s = ofCompany(id, who);
        if (s.status() != Solicitation.Status.PENDING) throw new BusinessException(ALREADY_ANSWERED);
        // a type the API does not know (a stored value the enum does not know) is never applied as an
        // allowance by default
        if (s.type() == null) throw new BusinessException(UNKNOWN_TYPE);
        if (!repo.reserve(id)) throw new BusinessException(ALREADY_ANSWERED);
        TimesheetResultDTO r = apply(s, a, who);
        String message = r.message() == null ? "Aplicado." : r.message();
        repo.finishApproval(id, message, Solicitation.cut(a.answer()), who.login());
        return new MessageDTO("Aprovado: " + message);
    }

    /** the same operations of the timesheet routes (punches/batch and allowance), in this transaction */
    private TimesheetResultDTO apply(SolicitationRow s, SolicitationApproveDTO a, CredentialsDTO who) {
        if (s.type() == Solicitation.Type.MISSING_PUNCH) {
            List<String> hours = a.hours() != null && !a.hours().isEmpty() ? a.hours() : s.hours();
            List<PunchHourDTO> punches = hours.stream()
                    .map(h -> new PunchHourDTO(h == null ? "" : h.trim(), null))
                    .toList();
            return timesheet.includeBatch(
                    new IncludeBatchDTO(
                            s.person(), a.justificationId(), List.of(new IncludeBatchDTO.Day(s.day(), punches))),
                    who);
        }
        Integer source = a.sourceEventId() != null && a.sourceEventId() != 0 ? a.sourceEventId() : s.sourceEvent();
        return timesheet.applyAllowance(
                new AllowanceDTO(
                        s.person(),
                        Solicitation.days(s.day(), s.until()),
                        source,
                        a.targetEventId(),
                        a.justificationId(),
                        a.wholeDay(),
                        a.allowanceHours()),
                who);
    }

    /* ------------------------------------------------------------------ helpers */

    /** the request, only when the employee belongs to a company the caller reaches (else 404, as before "não encontrado") */
    private SolicitationRow ofCompany(long id, CredentialsDTO who) {
        SolicitationRow s = repo.find(id);
        if (s == null || (who.companyIds() != null && (s.company() == null || !who.canReachCompany(s.company()))))
            throw new NotFoundException("Pedido não encontrado.");
        return s;
    }

    /** device routes: the X-Colaborador credential covers the employee and he is in the device's companies */
    private void requireOwnEmployee(Integer employeeId, CredentialsDTO who) {
        if (employeeId == null || employeeId <= 0) return;
        scope.checkEmployeeCredential(who, employeeId);
        scope.checkPerson(who, employeeId);
    }

    private static LocalDate until(SolicitationRequestDTO b) {
        boolean certificate = Solicitation.Type.MEDICAL_CERTIFICATE
                .name()
                .equalsIgnoreCase(String.valueOf(b.type()).trim());
        return certificate && b.until() != null && !b.until().isEmpty()
                ? date(b.until(), "até quando vale o atestado")
                : null;
    }

    private static LocalDate date(String v, String caption) {
        return DateUtils.parseIsoOrThrow(
                TextUtils.truncate(v == null ? "" : v, 10), () -> new BusinessException("Informe " + caption + "."));
    }

    /** photo of the certificate: data URL or base64 (the domain checks type and size) */
    private static Solicitation.Photo photo(String v) {
        if (v == null || v.isEmpty()) return null;
        byte[] bytes;
        try {
            bytes = EncryptUtils.decodeBase64OrDataUrl(v);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Foto inválida.");
        }
        return rule(() -> Solicitation.photo(bytes));
    }

    /** a domain rule: its refusal becomes 422 with the same message (409 for the duplicated request) */
    private static <T> T rule(Supplier<T> step) {
        try {
            return step.get();
        } catch (Solicitation.Duplicate e) {
            throw duplicate();
        } catch (Solicitation.Invalid e) {
            throw new BusinessException(e.getMessage());
        }
    }

    private static ConflictException duplicate() {
        return new ConflictException(new Solicitation.Duplicate().getMessage(), "DUPLICATED");
    }
}
