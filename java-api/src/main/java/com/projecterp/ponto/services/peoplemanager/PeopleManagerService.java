package com.projecterp.ponto.services.peoplemanager;

import com.projecterp.ponto.dao.peoplemanager.PeopleManagerDAO;
import com.projecterp.ponto.dtos.common.FaceRemovedDTO;
import com.projecterp.ponto.dtos.peoplemanager.ManagedEmployeeDTO;
import com.projecterp.ponto.dtos.peoplemanager.ManagerGrantDTO;
import com.projecterp.ponto.dtos.peoplemanager.PeopleManagerDTO;
import com.projecterp.ponto.dtos.peoplemanager.PhotoDTO;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.exceptions.UnauthorizedException;
import com.projecterp.ponto.model.PeopleManagerGrant;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.auth.SessionService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.image.PhotoUtils;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * People manager (PE-13). An employee marked in the registration (Work block) who changes people through the app —
 * registers, replaces or removes the photo/face — authenticated by their OWN face, checked by the server (employee
 * credential), without the site password. The app receives a 7-day grant bound to the tenant, the device's companies and
 * the manager; at every use the server checks that the person is STILL a manager and active (unmarking cuts it at once).
 * The company scope of the caller is CompanyScopeService (the same rule of every migrated module).
 */
@Service
@Slf4j
public class PeopleManagerService {
    static final String GRANT_PREFIX = "fcg_";
    static final int GRANT_BYTES = 24;
    static final int GRANT_DAYS = 7;
    static final int MAX_LOGIN = 80;
    static final int THUMBNAIL_PX = 96;
    static final String GRANT_ERROR = "GRANT_INVALID";

    private final PeopleManagerDAO dao;
    private final CompanyScopeService scope;

    public PeopleManagerService(PeopleManagerDAO dao, CompanyScopeService scope) {
        this.dao = dao;
        this.scope = scope;
    }

    /* ---------------------------------------------------------------- panel */
    @Transactional(readOnly = true)
    public PeopleManagerDTO get(long pk, CredentialsDTO who) {
        scope.checkPerson(who, (int) pk);
        return new PeopleManagerDTO(dao.isManager(pk), null);
    }

    /** marks or unmarks (unmarking cancels the grants the manager already had on the devices) */
    @Transactional
    public PeopleManagerDTO set(long pk, boolean manager, CredentialsDTO who) {
        scope.checkPerson(who, (int) pk);
        if (dao.employee(pk) == null) throw new NotFoundException("Colaborador não encontrado.");
        String by = who.login().length() > MAX_LOGIN ? who.login().substring(0, MAX_LOGIN) : who.login();
        String message;
        if (manager) {
            dao.mark(pk, by);
            message = "Agora é gestor de pessoas: altera fotos e rostos dos colaboradores pelo app, entrando pelo"
                    + " próprio rosto.";
        } else {
            dao.unmark(pk);
            dao.cancelGrantsOf(pk, who.tenant());
            message = "Não é mais gestor de pessoas (as liberações dele nos aparelhos foram canceladas).";
        }
        log.info("People manager pk {} {} by {}", pk, manager ? "marked" : "unmarked", by);
        return new PeopleManagerDTO(manager, message);
    }

    /* ---------------------------------------------------------------- device */
    /**
     * The grant for the manager just recognized: the employee credential (issued only after the server checked the face
     * read now against the registration) must cover this employee, whatever EMPLOYEE_CREDENTIAL_MODE says.
     */
    @Transactional(readOnly = true)
    public ManagerGrantDTO allow(long pk, CredentialsDTO device) {
        scope.checkPerson(device, (int) pk);
        boolean faceChecked =
                pk > 0 && device.employeeIds() != null && device.employeeIds().contains(pk);
        if (!faceChecked)
            throw new ForbiddenException(
                    "Reconheça o rosto do gestor de pessoas de novo (com internet).", "EMPLOYEE_CREDENTIAL_REQUIRED");
        String name = dao.activeManagerName(pk);
        if (name == null)
            throw new ForbiddenException(
                    "Só quem é gestor de pessoas altera pessoas pelo app (marque em Cadastros › Pessoas › Trabalho).",
                    "NOT_A_PEOPLE_MANAGER");
        String grant = GRANT_PREFIX + SessionService.randomHex(GRANT_BYTES);
        String login = "gestor de pessoas " + name;
        LocalDateTime expires = dao.saveGrant(
                SessionService.hash(grant),
                login.length() > MAX_LOGIN ? login.substring(0, MAX_LOGIN) : login,
                device.tenant(),
                device.companyIds(),
                pk,
                GRANT_DAYS);
        log.info("People manager grant for pk {} on device {}", pk, device.deviceId());
        return new ManagerGrantDTO(grant, expires, name);
    }

    @Transactional(readOnly = true)
    public List<ManagedEmployeeDTO> employees(String grant, CredentialsDTO device) {
        PeopleManagerGrant g = verify(grant, device.tenant());
        List<ManagedEmployeeDTO> out = new ArrayList<>();
        for (PeopleManagerDAO.ManagedEmployeeRow e : dao.activeEmployees(device.companyIds()))
            if (g.covers(e.company()))
                out.add(new ManagedEmployeeDTO(
                        e.id(), e.name(), e.badge(), e.payrollCode(), e.jobTitle(), e.hasFace(), e.hasDescriptor()));
        return out;
    }

    /** a 96 px thumbnail for the manager's list (only with the grant; the app shows it and does not keep it) */
    @Transactional(readOnly = true)
    public PhotoDTO photo(String grant, long pk, CredentialsDTO device) {
        scope.checkPerson(device, (int) pk);
        PeopleManagerGrant g = verify(grant, device.tenant());
        verifyEmployee(g, pk);
        String stored = dao.photo(pk);
        if (stored == null || stored.isBlank()) throw new NotFoundException("Sem foto.");
        String b64 = stored.trim().replaceFirst("^data:[^,]*,", "").replaceAll("\\s+", "");
        try {
            byte[] jpg = PhotoUtils.jpeg(
                    PhotoUtils.downscale(PhotoUtils.read(Base64.getDecoder().decode(b64)), THUMBNAIL_PX));
            return new PhotoDTO("data:image/jpeg;base64," + Base64.getEncoder().encodeToString(jpg));
        } catch (IllegalArgumentException | PhotoUtils.ImageError | IOException e) {
            log.warn(
                    "People manager thumbnail pk {}: unreadable photo ({})",
                    pk,
                    e.getClass().getSimpleName());
            throw new NotFoundException("Sem foto.");
        }
    }

    @Transactional
    public FaceRemovedDTO removeFace(String grant, long pk, CredentialsDTO device) {
        scope.checkPerson(device, (int) pk);
        PeopleManagerGrant g = verify(grant, device.tenant());
        verifyEmployee(g, pk);
        int n = dao.removeFace(pk);
        log.info("Face of pk {} removed by {}", pk, g.login());
        return new FaceRemovedDTO(n);
    }

    /* ---------------------------------------------------------------- grant rules */
    /** checks the grant (HR's or the manager's) the app sent */
    public PeopleManagerGrant verify(String grant, String tenant) {
        PeopleManagerGrant g = grant == null ? null : dao.findGrant(SessionService.hash(grant));
        if (g == null)
            throw new UnauthorizedException(
                    "Autorização do cadastro offline inválida: entre de novo com internet.", GRANT_ERROR);
        if (!g.tenant().equals(tenant)) throw new ForbiddenException("Autorização de outra base.", GRANT_ERROR);
        if (!g.withinDeadline())
            throw new UnauthorizedException("Autorização vencida: entre de novo com internet.", GRANT_ERROR);
        if (g.ofManager()) {
            if (dao.activeManagerName(g.manager()) == null)
                throw new ForbiddenException("Não é mais gestor de pessoas (ou está desligado).", GRANT_ERROR);
        } else if (!g.activeUser()) throw new ForbiddenException("Usuário do RH desativado.", GRANT_ERROR);
        return g;
    }

    /** the employee exists and is of a company the grant reaches */
    void verifyEmployee(PeopleManagerGrant g, long pk) {
        PeopleManagerDAO.EmployeeRow e = dao.employee(pk);
        if (e == null) throw new NotFoundException("Colaborador não encontrado.");
        checkCovered(g, e);
    }

    /**
     * The face registered offline by the app (persons module, POST /api/sync/faces/registration): the grant (HR or people
     * manager) of the caller's tenant and the employee's company. The login of the grant, for the log.
     */
    @Transactional(readOnly = true)
    public String registrationGrant(String grant, long personId, CredentialsDTO device) {
        PeopleManagerGrant g = verify(grant, device.tenant());
        verifyEmployee(g, personId);
        return g.login();
    }

    static void checkCovered(PeopleManagerGrant g, PeopleManagerDAO.EmployeeRow e) {
        if (!g.covers(e.company()))
            throw new ForbiddenException("Colaborador de empresa não liberada para este usuário.", "COMPANY_FORBIDDEN");
    }

    /** an error of the grant itself: the app asks a new one (legacy "erroGrant") */
    public static boolean isGrantError(ApiErrorException e) {
        return GRANT_ERROR.equals(e.getCode());
    }
}
