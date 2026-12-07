package com.projecterp.ponto.services.tenants;

import com.projecterp.ponto.configuration.AppConfig;
import com.projecterp.ponto.dao.auth.SessionsDAO;
import com.projecterp.ponto.dao.tenants.TenantProvisioningDAO;
import com.projecterp.ponto.dao.tenants.TenantsDAO;
import com.projecterp.ponto.dao.users.DevicesDAO;
import com.projecterp.ponto.dao.users.UsersDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.tenants.ActivateRequestDTO;
import com.projecterp.ponto.dtos.tenants.ActivationDTO;
import com.projecterp.ponto.dtos.tenants.AttachmentDTO;
import com.projecterp.ponto.dtos.tenants.AttachmentFileDTO;
import com.projecterp.ponto.dtos.tenants.CancelRequestDTO;
import com.projecterp.ponto.dtos.tenants.CancellationDTO;
import com.projecterp.ponto.dtos.tenants.TenantCompanyDTO;
import com.projecterp.ponto.dtos.tenants.TenantCountDTO;
import com.projecterp.ponto.dtos.tenants.TenantCountsDTO;
import com.projecterp.ponto.dtos.tenants.TenantDTO;
import com.projecterp.ponto.dtos.tenants.TenantsPageDTO;
import com.projecterp.ponto.enums.ActivationReason;
import com.projecterp.ponto.enums.CancellationStatus;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.EncryptUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/*
 * Client tenants (master only, admin port): list, monitor, companies, cancellation (only takes the tenant off the air;
 * nothing is deleted: docs/conformidade/TERMO-cancelamento-manual.md) and activation with the document that releases it
 * (bases_ativacoes_api never changes). The creation of a new tenant is TenantCreationService.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class TenantsService {
    static final int MIN_REASON = 10;
    static final int MAX_REASON = 1000;
    static final int MIN_DOCUMENT = 5;
    static final int MAX_DOCUMENT = 2000;
    static final int MAX_ATTACHMENT_NAME = 150;
    static final int MAX_ATTACHMENT_BYTES = 8 * 1024 * 1024;
    static final int ACTIVATIONS_SHOWN = 200;
    private static final Pattern ATTACHMENT_TYPES = Pattern.compile("application/pdf|image/(png|jpeg)");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final TenantsDAO tenants;
    private final UsersDAO users;
    private final DevicesDAO devices;
    private final SessionsDAO sessions;
    private final TenantProvisioningDAO provisioning;

    /** the tenant new ones copy the configuration from (PG_TEMPLATE_TENANT) */
    public static String templateTenant() {
        return AppConfig.env("PG_TEMPLATE_TENANT", "acme");
    }

    /* ---------------------------------------------------------------- reads */
    public TenantsPageDTO list() {
        List<TenantDTO> items = tenants.list().stream()
                .map(t -> new TenantDTO(t.id(), t.label(), t.database(), t.schema(), t.fixed()))
                .toList();
        return new TenantsPageDTO(templateTenant(), items);
    }

    /** employees per tenant (active, dismissed, with face), companies, users, devices and the last punch */
    public TenantCountsDTO counts() {
        Map<String, Integer> activeUsers = users.activeCountByTenant();
        Map<String, Integer> activeDevices = devices.activeCountByTenant();
        List<TenantCountDTO> items = new ArrayList<>();
        int total = 0;
        for (TenantsDAO.TenantRow t : tenants.list()) {
            int u = activeUsers.getOrDefault(t.id(), 0);
            int d = activeDevices.getOrDefault(t.id(), 0);
            TenantsDAO.CountsRow c;
            try {
                c = tenants.counts(t.id());
            } catch (RuntimeException e) { // a tenant down does not hide the others
                log.warn(
                        "Monitor: tenant {} did not answer ({})",
                        t.id(),
                        e.getClass().getSimpleName());
                items.add(new TenantCountDTO(t.id(), u, d, null, null, null, null, null, "Base não respondeu."));
                continue;
            }
            items.add(new TenantCountDTO(
                    t.id(), u, d, c.active(), c.dismissed(), c.withFace(), c.companies(), c.lastPunchAt(), null));
            total += c.active();
        }
        return new TenantCountsDTO(items, total);
    }

    public List<TenantCompanyDTO> companies(String id) {
        requireTenant(id);
        return tenants.companies(id).stream()
                .map(c -> new TenantCompanyDTO(c.id(), c.code(), c.name()))
                .toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<CancellationDTO> cancellations() {
        List<String> onAir = CancellationStatus.ON_AIR.stream()
                .map(CancellationStatus::storedCode)
                .toList();
        return tenants.cancellations(onAir).stream()
                .map(c -> new CancellationDTO(
                        c.tenant(),
                        c.label(),
                        c.date(),
                        c.reason(),
                        c.by(),
                        c.registeredAt(),
                        CancellationStatus.fromStored(c.status()),
                        c.result(),
                        c.processedAt()))
                .toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public List<ActivationDTO> activations() {
        return tenants.activations(ACTIVATIONS_SHOWN).stream()
                .map(a -> new ActivationDTO(
                        a.id(),
                        a.tenant(),
                        a.label(),
                        a.at(),
                        a.by(),
                        ActivationReason.fromStored(a.reason()),
                        a.document(),
                        a.attachmentName()))
                .toList();
    }

    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public AttachmentFileDTO attachment(long id) {
        TenantsDAO.AttachmentRow a = tenants.attachment(id);
        if (a == null || a.content() == null) throw new NotFoundException("Sem anexo.");
        return new AttachmentFileDTO(a.name(), a.type(), a.content());
    }

    /* ---------------------------------------------------------------- cancellation */
    /** cuts the access now (date today or before) or schedules it; the retention script archives at night */
    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO cancel(String id, CancelRequestDTO body, CredentialsDTO who) {
        requireTenant(id);
        if (id.equals(who.tenant()))
            throw new BusinessException("Esta é a base em uso agora: entre em outra base para cancelar esta.");
        validateCancellation(body);
        TenantsDAO.CancellationState current = tenants.cancellation(id);
        if (current != null && !CancellationStatus.ON_AIR.contains(CancellationStatus.fromStored(current.status())))
            throw new BusinessException("Esta base já está cancelada (" + current.status() + ").");
        boolean now = !body.date().isAfter(LocalDate.now());
        String turnedOff = now ? takeOffTheAir(id) : nothingTurnedOff();
        String reason = com.projecterp.ponto.utils.TextUtils.trimSpaces(body.reason());
        tenants.saveCancellation(
                id,
                body.date(),
                reason.length() > MAX_REASON ? reason.substring(0, MAX_REASON) : reason,
                who.login(),
                turnedOff,
                (now ? CancellationStatus.OFFLINE : CancellationStatus.PENDING).storedCode(),
                now ? LocalDateTime.now().withNano(0) : null);
        log.info("Tenant {} CANCELLED for {} by {}", id, body.date(), who.login());
        tenants.reload();
        return new MessageDTO(
                now
                        ? "Cliente cancelado em " + body.date()
                                + ": a base saiu do ar (acesso cortado). Nada foi apagado; para voltar, use Ativar."
                        : "Cancelamento agendado para " + body.date()
                                + ": nesse dia a base sai do ar. Nada é apagado.");
    }

    private static void validateCancellation(CancelRequestDTO body) {
        if (body.date() == null) throw new BusinessException("Informe a data do cancelamento.");
        String reason = com.projecterp.ponto.utils.TextUtils.trimSpacesOrEmpty(body.reason());
        if (reason.length() < MIN_REASON)
            throw new BusinessException("Informe o motivo do cancelamento (mínimo 10 caracteres).");
        // the button only takes the tenant off the air; archiving and deleting personal data is done by hand
        if (!Boolean.TRUE.equals(body.acknowledged()))
            throw new BusinessException("Leia e marque o termo: o cancelamento só tira a base do ar; nada é apagado.");
    }

    /** users (but the masters), devices, sessions and the tenant itself; what was turned off, for the activation */
    private String takeOffTheAir(String id) {
        List<String> turnedOffUsers = users.deactivateTenantUsers(id);
        List<Integer> turnedOffDevices = devices.deactivateTenantDevices(id);
        sessions.revokeAllOfTenant(id);
        boolean tenantOff = tenants.deactivate(id);
        return JSON.writeValueAsString(new TurnedOff(turnedOffUsers, turnedOffDevices, tenantOff));
    }

    private static String nothingTurnedOff() {
        return JSON.writeValueAsString(TurnedOff.NOTHING);
    }

    /* ---------------------------------------------------------------- activation */
    /** the tenant is on the air again (turns on what the cancellation turned off); the documentation is recorded */
    @Transactional(transactionManager = "masterTransactionManager")
    public MessageDTO activate(String id, ActivateRequestDTO body, CredentialsDTO who) {
        ActivationReason reason = body.reason();
        String document = com.projecterp.ponto.utils.TextUtils.trimSpacesOrEmpty(body.document());
        if (reason == null)
            throw new BusinessException(
                    "Escolha o motivo: reversão do cancelamento, pagamento/liberação de dívida ou outro.");
        if (document.length() < MIN_DOCUMENT)
            throw new BusinessException("Descreva a documentação que libera a base (ex.: aditivo nº 12/2026,"
                    + " comprovante de pagamento de 21/10/2026).");
        Attachment file = attachment(body.attachment());
        TenantsDAO.CancellationState current = tenants.cancellation(id);
        CancellationStatus status = current == null ? null : CancellationStatus.fromStored(current.status());
        if (current == null || CancellationStatus.ON_AIR.contains(status))
            throw new BusinessException("Esta base não está cancelada (situação: "
                    + (current == null ? "sem cancelamento" : current.status()) + ").");
        if (status == CancellationStatus.CLOSED) requireDatabaseStillThere(id);
        turnBackOn(id, current.reactivate());
        tenants.saveActivation(
                id,
                who.login(),
                who.clientIp(),
                current.status(),
                reason.storedCode(),
                document.length() > MAX_DOCUMENT ? document.substring(0, MAX_DOCUMENT) : document,
                file == null ? null : file.name(),
                file == null ? null : file.type(),
                file == null ? null : file.content());
        tenants.markActivated(
                id,
                CancellationStatus.ACTIVATED.storedCode(),
                "ativado por " + who.login() + " em " + LocalDateTime.now().format(WHEN) + " (" + reason.text() + ")");
        log.info("Tenant {} ACTIVATED by {}: {}", id, who.login(), reason.value());
        tenants.reload();
        return new MessageDTO("Base ativada: o cliente voltou a ter acesso (" + reason.text()
                + "). A documentação ficou registrada.");
    }

    record Attachment(String name, String type, byte[] content) {}

    /** optional attachment: PDF, PNG or JPG up to 8 MB */
    static Attachment attachment(AttachmentDTO a) {
        if (a == null) return null;
        String name = a.name() == null || a.name().isEmpty() ? "anexo" : a.name();
        String type = a.type() == null || a.type().isEmpty() ? "application/octet-stream" : a.type();
        if (!ATTACHMENT_TYPES.matcher(type).matches()) throw new BusinessException("Anexo: só PDF, PNG ou JPG.");
        byte[] content;
        try {
            content = EncryptUtils.decodeBase64OrDataUrl(a.base64());
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Anexo ilegível.");
        }
        if (content.length > MAX_ATTACHMENT_BYTES) throw new BusinessException("Anexo maior que 8 MB.");
        return new Attachment(
                name.length() > MAX_ATTACHMENT_NAME ? name.substring(0, MAX_ATTACHMENT_NAME) : name, type, content);
    }

    /** a tenant closed by hand: its database must still exist (only a manual removal deletes it) */
    private void requireDatabaseStillThere(String id) {
        TenantsDAO.TenantRow where = tenants.location(id);
        if (where == null) where = tenants.find(id);
        boolean exists = false;
        if (where != null)
            try {
                exists = provisioning.schemaExists(where.database(), where.schema());
            } catch (RuntimeException e) {
                log.warn(
                        "Tenant {}: database not checked ({})", id, e.getClass().getSimpleName());
            }
        if (!exists)
            throw new BusinessException("O banco desta base foi removido do servidor. Para trazer de volta, restaure o"
                    + " zip do encerramento (veja o LEIA-ME.txt dentro do zip) e ative de novo.");
    }

    private void turnBackOn(String id, String turnedOffJson) {
        TurnedOff r;
        try {
            r = turnedOffJson == null ? TurnedOff.NOTHING : JSON.readValue(turnedOffJson, TurnedOff.class);
        } catch (RuntimeException e) {
            r = TurnedOff.NOTHING;
        }
        if (!r.users().isEmpty()) users.reactivateTenantUsers(id, r.users());
        if (!r.devices().isEmpty()) devices.reactivateTenantDevices(id, r.devices());
        if (r.tenant()) tenants.reactivate(id);
    }

    private void requireTenant(String id) {
        if (tenants.find(id) == null) throw new NotFoundException("Base não encontrada.");
    }
}
