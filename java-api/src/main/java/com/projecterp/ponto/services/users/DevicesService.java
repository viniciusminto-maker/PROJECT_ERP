package com.projecterp.ponto.services.users;

import com.projecterp.ponto.dao.auth.TenantDirectoryDAO;
import com.projecterp.ponto.dao.users.DevicesDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.devices.DeviceCreateDTO;
import com.projecterp.ponto.dtos.devices.DeviceCreatedDTO;
import com.projecterp.ponto.dtos.devices.DeviceDTO;
import com.projecterp.ponto.dtos.devices.DeviceQrDTO;
import com.projecterp.ponto.dtos.users.WarehouseCredentialDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.security.Mfa;
import com.projecterp.ponto.services.auth.SessionService;
import com.projecterp.ponto.utils.TextUtils;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * Paired devices (the app's QR) and the warehouse credential of the offline app. Listing: any panel user, only the devices
 * of their tenant (a restricted user: only the devices of their companies; a device without companies belongs to the
 * whole tenant and stays with who reaches every company). Creating, deactivating, reactivating and showing the QR again
 * need ROLE_USERS_MANAGE (review A1) and the same reach. The token is only stored as a hash; the encrypted copy only
 * serves to show the QR again.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DevicesService {
    static final String TOKEN_PREFIX = "dvc_";
    static final int TOKEN_BYTES = 32;
    static final int QR_VERSION = 1;
    static final int MAX_NAME = 100;
    static final int WAREHOUSE_CREDENTIAL_BYTES = 32;
    static final int WAREHOUSE_CREDENTIAL_DAYS = 30;

    private final DevicesDAO devices;
    private final TenantDirectoryDAO tenants;
    private final ApiAddressService address;

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<DeviceDTO> list(CredentialsDTO who) {
        List<DeviceDTO> out = new ArrayList<>();
        for (DevicesDAO.DeviceRow d : devices.list(who.master() ? null : who.tenant()))
            if (who.master() || who.companyIds() == null || within(d.companyIds(), who.companyIds()))
                out.add(new DeviceDTO(
                        d.id(),
                        d.name(),
                        d.tenant(),
                        d.location(),
                        d.active(),
                        d.createdAt(),
                        d.lastUsedAt(),
                        d.companyIds()));
        return out;
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public DeviceCreatedDTO create(DeviceCreateDTO body, CredentialsDTO who, String host, String protocol) {
        String name = TextUtils.truncate(trim(body.name()), MAX_NAME);
        String tenant = who.master() ? trim(body.tenant()) : who.tenant();
        String location = TextUtils.truncate(trim(body.location()), MAX_NAME);
        if (name.isEmpty()) throw new BusinessException("nome obrigatório");
        if (!tenants.exists(tenant)) throw new BusinessException("base inválida");
        List<Integer> companies = companiesFor(body.companyIds(), who);
        String token = TOKEN_PREFIX + SessionService.randomHex(TOKEN_BYTES);
        int id = devices.insert(
                SessionService.hash(token),
                Mfa.encrypt(token),
                name,
                tenant,
                location.isEmpty() ? null : location,
                companies.isEmpty() ? null : companies);
        log.info("Device {} ({}) created by {}", name, tenant, who.login());
        return new DeviceCreatedDTO(
                id,
                name,
                tenant,
                location.isEmpty() ? null : location,
                new DeviceQrDTO(QR_VERSION, address.qrBase(host, protocol), token));
    }

    /** review N6: the companies of the device; a restricted user only creates devices of their own companies */
    static List<Integer> companiesFor(List<Integer> asked, CredentialsDTO who) {
        List<Integer> companies = new ArrayList<>();
        if (asked != null) for (Integer c : asked) if (c != null) companies.add(c);
        if (companies.isEmpty() && who.companyIds() != null) companies.addAll(who.companyIds());
        if (who.companyIds() != null && !who.companyIds().containsAll(companies))
            throw new ForbiddenException("Empresa fora do seu acesso.", "COMPANY_FORBIDDEN");
        return companies;
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public void deactivate(int id, CredentialsDTO who) {
        reachable(id, who);
        devices.setActive(id, false);
        log.info("Device {} deactivated by {}", id, who.login());
    }

    /** the same QR/token works again (a cancelled tenant does not: activate the tenant first) */
    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO reactivate(int id, CredentialsDTO who) {
        DevicesDAO.DeviceRow d = reachable(id, who);
        if (!tenants.exists(d.tenant()))
            throw new BusinessException("A base deste aparelho está fora do ar: ative a base antes.");
        String name = devices.setActive(id, true);
        log.info("Device {} reactivated by {}", name, who.login());
        return new MessageDTO("Aparelho " + name + " reativado: o QR que ele já tem volta a valer.");
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public DeviceQrDTO qr(int id, CredentialsDTO who, String host, String protocol) {
        DevicesDAO.DeviceRow d = reachable(id, who);
        String token = Mfa.decrypt(d.encryptedToken());
        if (token == null)
            throw new ConflictException(
                    "O QR deste aparelho não pode ser mostrado de novo: cadastre o aparelho outra vez.",
                    "QR_UNAVAILABLE");
        return new DeviceQrDTO(QR_VERSION, address.qrBase(host, protocol), token);
    }

    /** IDOR check: a device the caller may manage, or 404 (another tenant or company looks like "not found") */
    private DevicesDAO.DeviceRow reachable(int id, CredentialsDTO who) {
        DevicesDAO.DeviceRow d = devices.byId(id);
        if (d == null || !(who.master() || d.tenant().equals(who.tenant())))
            throw new NotFoundException("não encontrado");
        if (!who.master()
                && who.companyIds() != null
                && (d.companyIds().isEmpty() || !who.companyIds().containsAll(d.companyIds())))
            throw new NotFoundException("não encontrado");
        return d;
    }

    /* ---------------------------------------------------------------- warehouse credential */
    /** the offline warehouse app: a 30-day credential of this user on this device (the previous one stops working) */
    @Transactional(transactionManager = "masterTransactionManager")
    public WarehouseCredentialDTO warehouseCredential(String deviceToken, CredentialsDTO who) {
        DevicesDAO.DeviceRow d = devices.activeByTokenHash(SessionService.hash(trim(deviceToken)));
        if (d == null || !d.tenant().equals(who.tenant()))
            throw new BusinessException("Aparelho não reconhecido nesta base.");
        String credential = SessionService.randomHex(WAREHOUSE_CREDENTIAL_BYTES);
        OffsetDateTime expires = OffsetDateTime.now().plusDays(WAREHOUSE_CREDENTIAL_DAYS);
        devices.deactivateWarehouseCredentials(who.login(), d.id());
        devices.insertWarehouseCredential(SessionService.hash(credential), who.login(), who.tenant(), d.id(), expires);
        return new WarehouseCredentialDTO(credential, expires);
    }

    private static boolean within(List<Integer> deviceCompanies, List<Integer> callerCompanies) {
        return !deviceCompanies.isEmpty() && callerCompanies.containsAll(deviceCompanies);
    }

    /** the trim of the legacy API (JS: also the no-break space) */
    private static String trim(String s) {
        return com.projecterp.ponto.utils.TextUtils.trimSpacesOrEmpty(s);
    }
}
