package com.projecterp.ponto.services.persons;

import com.projecterp.ponto.dao.persons.OfflineAccessDAO;
import com.projecterp.ponto.dao.persons.PersonsDAO;
import com.projecterp.ponto.dtos.persons.CpfPersonDTO;
import com.projecterp.ponto.dtos.persons.CpfPersonLinkDTO;
import com.projecterp.ponto.dtos.persons.DeviceLoginDTO;
import com.projecterp.ponto.dtos.persons.FaceGrantDTO;
import com.projecterp.ponto.dtos.persons.FaceRegistrationDTO;
import com.projecterp.ponto.dtos.persons.FaceSaveResultDTO;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.InvalidRequestException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.exceptions.TooManyRequestsException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.peoplemanager.PeopleManagerService;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.HashUtils;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * What the app (paired device) does about persons without the HR login: the grant for registering faces offline
 * (issued to a panel user), the logins a device may accept offline, the lookup of a person by CPF (rate limited) and
 * the face registered offline (checked against the grant of the HR or of the people manager).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DeviceAccessService {
    /** the offline face registration grant lasts this many days */
    static final int GRANT_DAYS = 30;

    /** random bytes of a grant */
    static final int GRANT_BYTES = 24;

    /** CPF lookups per login (or IP) in a minute */
    static final int CPF_ATTEMPTS = 10;

    static final Duration CPF_WINDOW = Duration.ofMinutes(1);

    private static final SecureRandom RANDOM = new SecureRandom();

    private final OfflineAccessDAO offline;
    private final PersonsDAO persons;
    private final PeopleManagerService peopleManager;
    private final PersonFacesService faces;
    private final CompanyScopeService scope;

    /** recent CPF lookups per login/IP (only a rate limit, per instance) */
    private final Map<String, List<Long>> cpfAttempts = new ConcurrentHashMap<>();

    /** a grant (30 days) for the app to register faces without internet, issued to the panel user */
    @Transactional(transactionManager = "masterTransactionManager")
    public FaceGrantDTO faceGrant(CredentialsDTO who) {
        if (who.device() || who.login() == null || who.login().isEmpty())
            throw new ForbiddenException("Entre com o login do site.", "FORBIDDEN");
        byte[] b = new byte[GRANT_BYTES];
        RANDOM.nextBytes(b);
        String grant = "fcg_" + HexFormat.of().formatHex(b);
        String companies = who.companyIds() == null
                ? null
                : who.companyIds().stream().map(String::valueOf).collect(Collectors.joining(",", "[", "]"));
        var expires = offline.insertGrant(HashUtils.sha256Hex(grant), who.login(), who.tenant(), companies, GRANT_DAYS);
        log.info("Offline face grant issued to {}", who.login());
        return new FaceGrantDTO(grant, expires);
    }

    /**
     * the logins of this tenant (no master) the device may accept offline; a device with companies only gets the users
     * that reach one of them (or all). Only the logins: no password verifier goes to the device.
     */
    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<DeviceLoginDTO> deviceLogins(CredentialsDTO who) {
        if (!who.device()) throw new ForbiddenException("somente aparelho", "FORBIDDEN");
        return offline.deviceLogins(who.tenant(), who.companyIds()).stream()
                .map(DeviceLoginDTO::new)
                .toList();
    }

    /** the person of a CPF (active records only), at most 10 lookups a minute per login or IP */
    @Transactional(readOnly = true)
    public CpfPersonDTO byCpf(String typed, CredentialsDTO who) {
        throttle(who.login() != null && !who.login().isEmpty() ? who.login() : who.clientIp());
        String cpf = CpfUtils.last11(typed);
        if (!CpfUtils.isUsableKey(cpf)) throw new InvalidRequestException("CPF inválido.");
        List<PersonsDAO.ActiveCpfRow> rows = persons.activeByCpf(cpf);
        if (rows.isEmpty()) throw new NotFoundException("Nenhum colaborador ativo com este CPF.");
        List<CpfPersonLinkDTO> links = new ArrayList<>();
        for (PersonsDAO.ActiveCpfRow r : rows) {
            String link = CpfUtils.linkNumber(r.cpfDigits());
            links.add(new CpfPersonLinkDTO(
                    r.id(),
                    r.payrollCode(),
                    r.badge(),
                    r.company(),
                    r.jobTitle(),
                    r.cnpj(),
                    link.isEmpty() ? null : link));
        }
        String hash = CpfUtils.hash(cpf);
        return new CpfPersonDTO("cpf:" + hash, rows.get(0).name(), hash, links);
    }

    private void throttle(String key) {
        long now = System.currentTimeMillis();
        String k = key == null ? "" : key;
        boolean[] allowed = {false};
        cpfAttempts.compute(k, (x, old) -> {
            List<Long> l = new ArrayList<>();
            if (old != null) for (Long t : old) if (now - t < CPF_WINDOW.toMillis()) l.add(t);
            allowed[0] = l.size() < CPF_ATTEMPTS;
            if (allowed[0]) l.add(now);
            return l;
        });
        if (!allowed[0])
            throw new TooManyRequestsException("Muitas tentativas. Aguarde um minuto.", "TOO_MANY_ATTEMPTS");
    }

    /**
     * a face registered offline: the grant (HR or people manager) and the employee's company are checked by the people
     * manager module; here only the face is saved
     */
    public FaceSaveResultDTO registerOffline(FaceRegistrationDTO body, CredentialsDTO who) {
        int personId = body.personId() == null ? 0 : body.personId();
        scope.checkPerson(who, personId);
        String login = peopleManager.registrationGrant(body.grant(), personId, who);
        FaceSaveResultDTO saved = faces.saveChecked(
                personId, body.imageBase64(), body.descriptors(), null, Boolean.TRUE.equals(body.force()));
        log.info(
                "Offline face of person {} registered by {} (done at {})",
                personId,
                login,
                body.doneAt() == null ? "?" : body.doneAt());
        return saved;
    }
}
