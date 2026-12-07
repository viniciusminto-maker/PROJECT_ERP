package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.dao.ppe.CaepiDAO;
import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO.ItemRow;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO.MovementRow;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.ppe.AppRequestDTO;
import com.projecterp.ponto.dtos.ppe.AppRequestItemDTO;
import com.projecterp.ponto.dtos.ppe.AppTermDTO;
import com.projecterp.ponto.dtos.ppe.CaDTO;
import com.projecterp.ponto.dtos.ppe.FileDTO;
import com.projecterp.ponto.dtos.ppe.InventoryCountDTO;
import com.projecterp.ponto.dtos.ppe.InventoryCountItemDTO;
import com.projecterp.ponto.dtos.ppe.InventoryResultDTO;
import com.projecterp.ponto.dtos.ppe.InventoryScreenDTO;
import com.projecterp.ponto.dtos.ppe.MovementCompleteDTO;
import com.projecterp.ponto.dtos.ppe.MovementCompletedDTO;
import com.projecterp.ponto.dtos.ppe.MovementCreateDTO;
import com.projecterp.ponto.dtos.ppe.MovementCreatedDTO;
import com.projecterp.ponto.dtos.ppe.MovementDTO;
import com.projecterp.ponto.dtos.ppe.MovementDetailDTO;
import com.projecterp.ponto.dtos.ppe.MovementItemDTO;
import com.projecterp.ponto.dtos.ppe.MovementItemInputDTO;
import com.projecterp.ponto.dtos.ppe.PossessionDTO;
import com.projecterp.ponto.dtos.ppe.PpeSettingsDTO;
import com.projecterp.ponto.dtos.ppe.ProfileItemDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.enums.PpeReasonType;
import com.projecterp.ponto.enums.PpeStockTransactionType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.LegacyHashFormat;
import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.security.Passwords;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.HashUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * PPE movements: request -> delivery / return / transfer / disposal, the completion with the face (or the warehouse
 * password) that writes the stock and the term, cancel, the terms (PDF/ZIP), inventories and the app request. Business
 * rules only, no HTTP; one transaction per operation.
 */
@Service
@RequiredArgsConstructor
public class PpeMovementService {
    private static final Pattern JPEG = Pattern.compile("^data:image/jpeg;base64,([A-Za-z0-9+/=]+)$");
    private static final Pattern PNG = Pattern.compile("^data:image/png;base64,([A-Za-z0-9+/=]+)$");
    private static final String PDF = "application/pdf";

    private final PpeDAO ppe;
    private final PpeMovementDAO movements;
    private final PpeService rules;
    private final CaepiService caepi;
    private final PpePdfService pdf;

    /* ======================================================================= create */

    /** a valid line of a new movement */
    record NewItem(int materialId, int quantity, Integer reasonId) {}

    @Transactional
    public MovementCreatedDTO create(MovementCreateDTO b, PpeCaller caller) {
        PpeMovementType type = b.type();
        if (type == null) throw new BusinessException("Tipo de movimento inválido.");
        int person = checkPerson(type, b.personId(), caller);
        String warehouse = PpeRules.clip(b.warehouse(), PpeRules.WAREHOUSE_CODE_MAX);
        if (warehouse.isEmpty()) warehouse = PpeRules.DEFAULT_WAREHOUSE;
        String destination = type == PpeMovementType.TRANSFER
                ? PpeRules.clip(b.destinationWarehouse(), PpeRules.WAREHOUSE_CODE_MAX)
                : null;
        checkWarehouses(type, warehouse, destination);
        List<NewItem> items = newItems(b.itemsOrEmpty());
        Map<Integer, PpeDAO.MaterialState> materials =
                ppe.materialStates(items.stream().map(NewItem::materialId).toList());
        for (NewItem it : items) {
            PpeDAO.MaterialState m = materials.get(it.materialId());
            if (m == null || !m.active()) throw new BusinessException("Material inválido ou inativo na lista.");
        }
        items = withDefaultReasons(type, items);
        boolean fromEmployee = b.disposalFromEmployee();
        if (fromEmployee) checkHeldByEmployee(person, items);
        String offlineId = PpeRules.clipOrNull(b.offlineId(), PpeRules.OFFLINE_ID_MAX);
        if (offlineId != null) {
            Integer already = movements.movementByOfflineId(offlineId);
            if (already != null) return new MovementCreatedDTO(already, true, "Movimento já recebido.");
        }
        Instant when = offlineMoment(b.happenedAt(), caller);
        int id = movements.insertMovement(new PpeMovementDAO.NewMovement(
                type.dbValue(),
                person,
                warehouse,
                destination,
                b.reasonId(),
                PpeRules.clipOrNull(b.notes(), PpeRules.MOVEMENT_NOTES_MAX),
                caller.login(),
                offlineId,
                when == null ? null : when.atOffset(java.time.ZoneOffset.UTC),
                fromEmployee));
        movements.setCode(id, PpeRules.code(type.codePrefix(), id));
        for (NewItem it : items)
            movements.insertItem(
                    id,
                    it.materialId(),
                    it.quantity(),
                    materials.get(it.materialId()).unitPrice(),
                    it.reasonId());
        return new MovementCreatedDTO(id, false, createdLabel(type) + ": confirme com o rosto para concluir.");
    }

    /**
     * a disposal of items that are with the employee: each quantity at most what the employee holds of that material
     * (completed deliveries minus returns and earlier disposals by the employee); 422 otherwise
     */
    void checkHeldByEmployee(int personId, List<NewItem> items) {
        Map<Integer, PossessionDTO> held = new HashMap<>();
        for (PossessionDTO p : movements.possession(personId)) held.put(p.materialId(), p);
        for (NewItem it : items) {
            PossessionDTO p = held.get(it.materialId());
            int balance = p == null ? 0 : p.balance();
            if (it.quantity() > balance)
                throw new BusinessException(
                        balance == 0
                                ? "O colaborador não está com este material"
                                        + (p == null ? "" : ": " + p.description())
                                        + ". Para descartar do estoque, desmarque \"O item está com o colaborador\"."
                                : "O colaborador está com só " + balance + " de " + p.description() + ": informe até "
                                        + balance + " para descartar.");
        }
    }

    /** the employee (carrier, responsible) not deleted and of the caller's companies */
    private int checkPerson(PpeMovementType type, Integer personId, PpeCaller caller) {
        var company =
                personId == null ? java.util.Optional.<PpeDAO.PersonCompany>empty() : ppe.personCompany(personId, true);
        if (company.isEmpty() || !caller.canReachCompany(company.get().companyId()))
            throw new BusinessException(
                    switch (type) {
                        case TRANSFER -> "Escolha o transportador.";
                        case DISPOSAL -> "Escolha o responsável pelo descarte.";
                        default -> "Escolha o colaborador.";
                    });
        return personId;
    }

    private void checkWarehouses(PpeMovementType type, String warehouse, String destination) {
        if (ppe.warehouseName(warehouse, true) == null) throw new BusinessException("Escolha o almoxarifado.");
        if (type != PpeMovementType.TRANSFER) return;
        if (destination.isEmpty() || destination.equals(warehouse))
            throw new BusinessException("Escolha o almoxarifado de destino (diferente da origem).");
        if (ppe.warehouseName(destination, true) == null)
            throw new BusinessException("Almoxarifado de destino inválido.");
    }

    static List<NewItem> newItems(List<MovementItemInputDTO> input) {
        List<NewItem> items = new ArrayList<>();
        for (MovementItemInputDTO x : input)
            if (x != null && x.materialId() != null && x.materialId() != 0 && x.quantity() != null && x.quantity() > 0)
                items.add(new NewItem(x.materialId(), x.quantity(), x.reasonId()));
        if (items.isEmpty()) throw new BusinessException("Inclua pelo menos um item com quantidade.");
        if (items.stream().map(NewItem::materialId).distinct().count() != items.size())
            throw new BusinessException("O mesmo material está repetido: some as quantidades numa linha só.");
        return items;
    }

    /** a return gets the first return reason, a disposal the second disposal reason, when the line has none */
    private List<NewItem> withDefaultReasons(PpeMovementType type, List<NewItem> items) {
        Integer fallback =
                switch (type) {
                    case RETURN -> ppe.defaultReason(PpeReasonType.RETURN.code(), 0);
                    case DISPOSAL -> ppe.defaultReason(PpeReasonType.DISPOSAL.code(), 1);
                    default -> null;
                };
        if (type != PpeMovementType.RETURN && type != PpeMovementType.DISPOSAL) return items;
        return items.stream()
                .map(it -> it.reasonId() == null || it.reasonId() == 0
                        ? new NewItem(it.materialId(), it.quantity(), fallback)
                        : it)
                .toList();
    }

    static String createdLabel(PpeMovementType type) {
        return switch (type) {
            case DELIVERY -> "Requisição criada";
            case RETURN -> "Devolução criada";
            case TRANSFER -> "Transporte criado";
            case DISPOSAL -> "Descarte criado";
        };
    }

    private static Instant offlineMoment(String happenedAt, PpeCaller caller) {
        return PpeRules.offlineMoment(happenedAt, caller.device(), Instant.now(), Constants.ZONE);
    }

    /* ======================================================================= read, cancel */

    /** the movement of the caller's companies; 404 otherwise */
    MovementRow movementOf(int id, PpeCaller caller) {
        MovementRow v = movements.movement(id);
        if (v == null || !caller.canReachCompany(v.companyId()))
            throw new NotFoundException("Movimento não encontrado.");
        return v;
    }

    @Transactional(readOnly = true)
    public MovementDetailDTO detail(int id, PpeCaller caller) {
        MovementRow v = movementOf(id, caller);
        List<ItemRow> items = movements.movementItems(id);
        Map<String, CaepiDAO.Validity> official = rules.officialValidity(
                items.stream().map(PpeMovementService::caOf).toList());
        LocalDate today = DateUtils.todayDate();
        List<MovementItemDTO> out = new ArrayList<>();
        for (ItemRow i : items) {
            String ca = caOf(i);
            PpeService.CaState s = PpeService.caState(
                    ca, i.caValidUntil(), null, PpeService.notBlank(ca) ? official.get(ca) : null, today);
            out.add(new MovementItemDTO(
                    i.materialId(),
                    i.materialCode(),
                    i.description(),
                    PpeMaterialType.fromStored(i.materialType()),
                    i.hasPhoto(),
                    i.quantity(),
                    ca,
                    s.validUntil(),
                    s.status(),
                    s.official(),
                    s.expired(),
                    s.daysLeft(),
                    i.unitPrice(),
                    i.reasonId(),
                    i.reason(),
                    i.returnsToStock(),
                    i.nextReplacement() == null ? null : i.nextReplacement().toString(),
                    i.replacementDays()));
        }
        return new MovementDetailDTO(dto(v), out);
    }

    /** the CA saved at completion, or the material's */
    static String caOf(ItemRow i) {
        return PpeService.notBlank(i.caNumber()) ? i.caNumber() : i.materialCa();
    }

    static MovementDTO dto(MovementRow v) {
        return new MovementDTO(
                v.id(),
                v.code(),
                PpeMovementType.nameOf(v.type()),
                PpeMovementStatus.nameOf(v.status()),
                v.personId(),
                v.name(),
                v.badge(),
                v.companyId(),
                v.company(),
                v.companyDocument(),
                v.jobTitle(),
                v.warehouse(),
                v.warehouseName(),
                v.destinationWarehouse(),
                v.destinationName(),
                v.reasonId(),
                v.reason(),
                v.notes(),
                v.createdBy(),
                v.createdAt(),
                v.completedAt(),
                v.completedBy(),
                v.faceSimilarity(),
                v.faceChecked(),
                v.confirmation(),
                v.hash(),
                v.ip(),
                v.geolocation(),
                v.termText(),
                v.arrivedAt(),
                v.receivedBy(),
                v.cancelledAt(),
                v.cancelledBy(),
                v.cancelReason(),
                v.offlineId(),
                v.sentAt(),
                v.photo() != null,
                v.itemPhoto() != null,
                v.signature() != null,
                v.fromEmployee());
    }

    /** cancels a PENDING movement of the caller's companies */
    @Transactional
    public MessageDTO cancel(int id, String reason, PpeCaller caller) {
        movementOf(id, caller);
        if (!movements.cancel(id, caller.login(), PpeRules.clipOrNull(reason, PpeRules.NOTES_MAX)))
            throw new BusinessException("Só dá para cancelar um movimento pendente.");
        return new MessageDTO("Movimento cancelado.");
    }

    /* ======================================================================= completion */

    /** the files and the face result of a completion, already checked */
    record Evidence(
            byte[] photo, byte[] signature, byte[] itemPhoto, PpeService.Verification face, String confirmation) {}

    @Transactional
    public MovementCompletedDTO complete(int id, MovementCompleteDTO b, PpeCaller caller) {
        MovementRow v = movementOf(id, caller);
        PpeMovementType type = PpeMovementType.fromDb(v.type());
        PpeMovementStatus status = PpeMovementStatus.fromDb(v.status());
        boolean arrival = type == PpeMovementType.TRANSFER && status == PpeMovementStatus.IN_TRANSIT;
        String offlineId = PpeRules.clipOrNull(b.offlineId(), PpeRules.OFFLINE_ID_MAX);
        if (!arrival && status == PpeMovementStatus.COMPLETED && offlineId != null && offlineId.equals(v.offlineId()))
            return new MovementCompletedDTO(null, null, true, "Já registrado."); // resend of the app offline
        if (!arrival && status != PpeMovementStatus.PENDING)
            throw new BusinessException("Este movimento já foi concluído ou cancelado.");
        String chosen = chosenWarehouse(type, v, b.warehouse());
        List<ItemRow> items = movements.movementItems(id);
        if (arrival) return confirmArrival(v, items, caller);
        Evidence evidence = evidence(v, b, caller);
        String warehouse = chosen != null ? chosen : v.warehouse();
        String warehouseName = chosen != null ? ppe.warehouseName(chosen, true) : v.warehouseName();
        String text = termText(type, v, warehouseName, warehouse);
        Instant when = offlineMoment(b.happenedAt(), caller);
        if (chosen != null) movements.setWarehouse(id, chosen);
        OffsetDateTime now = PpeRules.millis(when != null ? when.atOffset(java.time.ZoneOffset.UTC) : movements.now());
        if (when != null) movements.markOffline(id, offlineId);
        if (v.fromEmployee()) checkHeldByEmployee(v.personId(), newItemsOf(items));
        moveStock(type, v, warehouse, items, now, caller.login());
        movements.complete(
                id,
                new PpeMovementDAO.Completion(
                        type == PpeMovementType.TRANSFER
                                ? PpeMovementStatus.IN_TRANSIT.dbValue()
                                : PpeMovementStatus.COMPLETED.dbValue(),
                        now,
                        caller.login(),
                        evidence.photo(),
                        evidence.face().similarity() == null
                                ? null
                                : BigDecimal.valueOf(evidence.face().similarity()),
                        termHash(id, type, v.personId(), items, text, now, evidence, v.fromEmployee()),
                        ip(caller),
                        geo(b),
                        text,
                        evidence.itemPhoto(),
                        evidence.face().verified(),
                        evidence.confirmation(),
                        evidence.signature()));
        return new MovementCompletedDTO(
                evidence.face().similarity(),
                evidence.face().verified(),
                false,
                completedMessage(type, v, evidence, caller.login()));
    }

    /** a pending delivery can leave from another (active) warehouse chosen now; null = keep the movement's */
    private String chosenWarehouse(PpeMovementType type, MovementRow v, String asked) {
        String chosen = PpeRules.clip(asked, PpeRules.WAREHOUSE_CODE_MAX);
        if (type != PpeMovementType.DELIVERY || chosen.isEmpty() || chosen.equals(v.warehouse())) return null;
        if (ppe.warehouseName(chosen, true) == null) throw new BusinessException("Escolha o almoxarifado.");
        return chosen;
    }

    /** a transfer in transit arrived: the stock enters the destination warehouse */
    private MovementCompletedDTO confirmArrival(MovementRow v, List<ItemRow> items, PpeCaller caller) {
        for (ItemRow it : items)
            rules.adjustStock(new PpeService.StockMove(
                    it.materialId(),
                    v.destinationWarehouse(),
                    it.quantity(),
                    PpeStockTransactionType.TRANSFER_IN.dbValue(),
                    caller.login(),
                    v.id(),
                    null,
                    v.warehouse(),
                    false));
        movements.confirmArrival(v.id(), caller.login());
        String destination = v.destinationName() != null ? v.destinationName() : v.destinationWarehouse();
        return new MovementCompletedDTO(
                null, null, false, "Chegada confirmada em " + destination + ": estoque atualizado.");
    }

    /** the confirmation (face or warehouse password), the photos and the signature, checked */
    private Evidence evidence(MovementRow v, MovementCompleteDTO b, PpeCaller caller) {
        boolean byPassword = b.byPassword();
        if (byPassword) checkWarehousePassword(b, caller);
        byte[] photo = dataUrl(JPEG, b.photo());
        if (!byPassword && (photo == null || photo.length < PpeRules.MIN_FACE_PHOTO_BYTES))
            throw new BusinessException("Tire a foto da pessoa (câmera) ou confirme com a senha.");
        if (photo != null && photo.length > PpeRules.MAX_PHOTO_BYTES)
            throw new BusinessException("Foto grande demais.");
        byte[] signature = dataUrl(PNG, b.signature());
        if (signature != null && signature.length > PpeRules.MAX_SIGNATURE_BYTES)
            throw new BusinessException("Assinatura grande demais.");
        byte[] itemPhoto = dataUrl(JPEG, b.itemPhoto());
        if (itemPhoto != null && itemPhoto.length > PpeRules.MAX_PHOTO_BYTES)
            throw new BusinessException("Foto do item grande demais.");
        PpeService.Verification face = byPassword && b.faceDescriptor() == null
                ? new PpeService.Verification(null, false, "confirmado com a senha de " + caller.login())
                : rules.verifyFace(v.personId(), b.faceDescriptor());
        return new Evidence(photo, signature, itemPhoto, face, byPassword ? "SENHA:" + caller.login() : "FACE");
    }

    /**
     * Confirmation by password: the password of the panel user logged in the warehouse; the warehouse login of the app
     * offline already checked it on the device.
     */
    private void checkWarehousePassword(MovementCompleteDTO b, PpeCaller caller) {
        if (caller.warehouseLogin() && Boolean.TRUE.equals(b.passwordCheckedOffline())) return;
        String login = caller.credentials().login();
        if (login == null || login.isEmpty() || caller.device())
            throw new ForbiddenException(
                    "Confirmação por senha só com o login do almoxarifado (usuário do site).", "PASSWORD_CONFIRMATION");
        String password = b.password() == null ? "" : b.password();
        for (String hash : movements.passwordHashes(login)) if (Passwords.verify(password, hash)) return;
        throw new ForbiddenException("Senha incorreta.", "WRONG_PASSWORD");
    }

    static byte[] dataUrl(Pattern p, String value) {
        Matcher m = p.matcher(value == null ? "" : value);
        return m.find() ? EncryptUtils.decodeLenient(m.group(1)) : null;
    }

    /** the term text of the settings with company, origin and destination */
    private String termText(PpeMovementType type, MovementRow v, String warehouseName, String warehouse) {
        PpeSettingsDTO s = ppe.settings();
        String template = s == null
                ? ""
                : switch (type) {
                    case DELIVERY -> s.deliveryText();
                    case RETURN -> s.returnText();
                    case TRANSFER -> s.transferText();
                    case DISPOSAL -> s.disposalText();
                };
        return PpeRules.termText(
                template,
                PpeService.notBlank(v.company()) ? v.company() : "a empresa",
                PpeService.notBlank(warehouseName) ? warehouseName : warehouse,
                PpeService.notBlank(v.destinationName())
                        ? v.destinationName()
                        : v.destinationWarehouse() == null ? "" : v.destinationWarehouse());
    }

    /** the stock of each item and its CA (and next replacement of a delivery) at the time of the term */
    private void moveStock(
            PpeMovementType type,
            MovementRow v,
            String warehouse,
            List<ItemRow> items,
            OffsetDateTime now,
            String user) {
        PpeSettingsDTO settings = ppe.settings();
        boolean blocking = settings != null && settings.blocksWithoutStock();
        Map<Integer, Integer> profile = new HashMap<>();
        if (type == PpeMovementType.DELIVERY)
            for (ProfileItemDTO x : ppe.personProfile(v.personId())) profile.put(x.materialId(), x.replacementDays());
        LocalDate today = now.atZoneSameInstant(Constants.ZONE).toLocalDate();
        for (ItemRow it : items) {
            PpeDAO.MaterialCa mat = ppe.materialCaValidity(it.materialId());
            CaDTO official = mat != null && PpeService.notBlank(mat.caNumber()) ? caepi.find(mat.caNumber()) : null;
            LocalDate caValidity = official != null && official.validUntil() != null
                    ? LocalDate.parse(official.validUntil())
                    : mat == null ? null : mat.caValidUntil();
            LocalDate next = null;
            switch (type) {
                case DELIVERY -> {
                    Integer days = profile.get(it.materialId());
                    if (days == null || days == 0) days = it.replacementDays();
                    if (days != null && days != 0) next = today.plusDays(days);
                    rules.adjustStock(new PpeService.StockMove(
                            it.materialId(),
                            warehouse,
                            -it.quantity(),
                            PpeStockTransactionType.DELIVERY.dbValue(),
                            user,
                            v.id(),
                            null,
                            null,
                            blocking));
                }
                case RETURN -> returnItem(it, warehouse, user, v);
                case DISPOSAL -> disposeItem(it, warehouse, user, v);
                case TRANSFER ->
                    rules.adjustStock(new PpeService.StockMove(
                            it.materialId(),
                            warehouse,
                            -it.quantity(),
                            PpeStockTransactionType.TRANSFER_OUT.dbValue(),
                            user,
                            v.id(),
                            null,
                            v.destinationWarehouse(),
                            blocking));
            }
            movements.updateItemCa(v.id(), it.materialId(), mat == null ? null : mat.caNumber(), caValidity, next);
        }
    }

    /**
     * a disposal from the warehouse stock takes the quantity out of the stock; a disposal of an item that was with the
     * employee does not change the stock: only the transaction (quantity 0) with a note, as a return with a discard
     * reason, and the item leaves the employee's possession (PpeMovementDAO.holding)
     */
    private void disposeItem(ItemRow it, String warehouse, String user, MovementRow v) {
        String reason = PpeService.notBlank(it.reason()) ? it.reason() : "descarte";
        if (!v.fromEmployee()) {
            rules.adjustStock(new PpeService.StockMove(
                    it.materialId(),
                    warehouse,
                    -it.quantity(),
                    PpeStockTransactionType.DISPOSAL.dbValue(),
                    user,
                    v.id(),
                    v.code() + ": " + reason,
                    null,
                    false));
            return;
        }
        ppe.insertTransaction(new PpeDAO.Transaction(
                it.materialId(),
                warehouse,
                null,
                PpeStockTransactionType.DISPOSAL.dbValue(),
                0,
                user,
                v.id(),
                v.code() + ": " + it.quantity() + "x descartado(s) pelo colaborador (estava com ele): " + reason));
    }

    /** the lines of a stored movement as new lines (material, quantity, reason) */
    static List<NewItem> newItemsOf(List<ItemRow> items) {
        return items.stream()
                .map(i -> new NewItem(i.materialId(), i.quantity(), i.reasonId()))
                .toList();
    }

    /** a returned item goes back to the stock, unless its reason says it is discarded/lost (only the transaction) */
    private void returnItem(ItemRow it, String warehouse, String user, MovementRow v) {
        if (!Boolean.FALSE.equals(it.returnsToStock())) {
            rules.adjustStock(new PpeService.StockMove(
                    it.materialId(),
                    warehouse,
                    it.quantity(),
                    PpeStockTransactionType.RETURN.dbValue(),
                    user,
                    v.id(),
                    null,
                    null,
                    false));
            return;
        }
        ppe.insertTransaction(new PpeDAO.Transaction(
                it.materialId(),
                warehouse,
                null,
                PpeStockTransactionType.DISPOSAL.dbValue(),
                0,
                user,
                v.id(),
                it.quantity() + "x devolvido(s) para descarte/perda: " + (it.reason() == null ? "" : it.reason())));
    }

    /** the verification code of the term: SHA-256 of the content (id, type, person, items, text, time) and the images */
    private String termHash(
            int id,
            PpeMovementType type,
            int personId,
            List<ItemRow> items,
            String text,
            OffsetDateTime now,
            Evidence e,
            boolean fromEmployee) {
        String content = LegacyHashFormat.termHashContent(
                id,
                type.dbValue(),
                personId,
                items.stream()
                        .map(i -> new int[] {i.materialId(), i.quantity()})
                        .toList(),
                text,
                now.toInstant(),
                fromEmployee);
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        all.writeBytes(content.getBytes(StandardCharsets.UTF_8));
        for (byte[] part : new byte[][] {e.photo(), e.itemPhoto(), e.signature()})
            if (part != null) all.writeBytes(part);
        return HashUtils.sha256Hex(all.toByteArray());
    }

    /** the first address of the client (cut to 60) */
    static String ip(PpeCaller caller) {
        String ip = caller.clientIp() == null
                ? ""
                : caller.clientIp().split(",", -1)[0].strip();
        return ip.length() > 60 ? ip.substring(0, 60) : ip;
    }

    /** "lat, lng" with 5 decimals; null without a valid position */
    static String geo(MovementCompleteDTO b) {
        if (b.geo() == null || b.geo().lat() == null || b.geo().lng() == null) return null;
        if (!Double.isFinite(b.geo().lat()) || !Double.isFinite(b.geo().lng())) return null;
        return PpeRules.geolocation(b.geo().lat(), b.geo().lng());
    }

    private static String completedMessage(PpeMovementType type, MovementRow v, Evidence e, String user) {
        String how = e.face().verified()
                ? "rosto conferido: " + PpeRules.percent(e.face().similarity()) + "%"
                : e.confirmation().startsWith("SENHA:")
                        ? "confirmado com a senha de " + user
                        : "rosto NÃO conferido — " + e.face().warning();
        if (type == PpeMovementType.TRANSFER)
            return "Retirada registrada (" + how + "): materiais em trânsito até "
                    + (v.destinationName() != null ? v.destinationName() : v.destinationWarehouse()) + ".";
        String done =
                switch (type) {
                    case DELIVERY -> "Entrega registrada";
                    case RETURN -> "Devolução registrada";
                    default -> "Descarte registrado";
                };
        return done + " (" + how + "). Termo gerado.";
    }

    /* ======================================================================= terms */

    /** the term PDF of a completed movement of the caller's companies */
    @Transactional(readOnly = true)
    public FileDTO term(int id, PpeCaller caller) {
        MovementRow v = movementOf(id, caller);
        if (v.completedAt() == null) throw new BusinessException("O termo sai depois da confirmação com o rosto.");
        return FileDTO.inline(termPdf(v), PDF, "termo-" + v.code() + ".pdf");
    }

    private byte[] termPdf(MovementRow v) {
        return pdf.term(v, movements.movementItems(v.id()), rules.registeredPhoto(v.personId()));
    }

    /** the terms of the movements marked (completed, of the caller's companies): one PDF or a ZIP */
    @Transactional(readOnly = true)
    public FileDTO terms(List<Integer> ids, String format, PpeCaller caller) {
        Set<Integer> unique = new LinkedHashSet<>();
        for (Integer i : ids) if (i != null && i != 0) unique.add(i);
        if (unique.isEmpty()) throw new BusinessException("Marque pelo menos um movimento concluído.");
        if (unique.size() > PpeRules.MAX_TERMS_PER_DOWNLOAD)
            throw new BusinessException("No máximo 300 termos por vez: filtre um período menor.");
        Map<MovementRow, byte[]> pdfs = new LinkedHashMap<>();
        for (int id : unique) {
            MovementRow v = movements.movement(id);
            if (v == null || v.completedAt() == null || !caller.canReachCompany(v.companyId())) continue;
            pdfs.put(v, termPdf(v));
        }
        if (pdfs.isEmpty())
            throw new BusinessException("Nenhum dos marcados tem termo (só movimentos concluídos geram termo).");
        String day = DateUtils.today();
        if ("pdf".equals(format))
            return FileDTO.attachment(pdf.join(List.copyOf(pdfs.values())), PDF, "termos-epi-" + day + ".pdf");
        return FileDTO.attachment(zip(pdfs), "application/zip", "termos-epi-" + day + ".zip");
    }

    static byte[] zip(Map<MovementRow, byte[]> pdfs) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Set<String> names = new HashSet<>();
        try (ZipOutputStream z = new ZipOutputStream(out)) {
            for (var e : pdfs.entrySet()) {
                String name = e.getKey().code() + "-" + fileName(e.getKey().name()) + ".pdf";
                if (!names.add(name)) continue;
                z.putNextEntry(new ZipEntry(name));
                z.write(e.getValue());
                z.closeEntry();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** the name without accents, other characters as "_", at most 40 */
    static String fileName(String name) {
        String s = Normalizer.normalize(name == null ? "" : name, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9]+", "_");
        return s.length() > 40 ? s.substring(0, 40) : s;
    }

    /** the term of a completed movement for the employee in the app (only their own) */
    @Transactional(readOnly = true)
    public AppTermDTO appTerm(int id, Integer personId, PpeCaller caller) {
        rules.checkEmployeeAccess(caller, personId);
        MovementRow v = movements.movement(id);
        if (v == null) throw new NotFoundException("Movimento não encontrado.");
        if (personId == null || personId == 0 || v.personId() != personId)
            throw new ForbiddenException("Este termo não é deste colaborador.", "NOT_YOUR_TERM");
        if (v.completedAt() == null) throw new BusinessException("O termo sai depois que a entrega é concluída.");
        return new AppTermDTO(
                v.code(),
                PpeMovementType.nameOf(v.type()),
                "termo-" + v.code() + ".pdf",
                EncryptUtils.encodeBase64(termPdf(v)));
    }

    /* ======================================================================= inventory */

    @Transactional(readOnly = true)
    public InventoryScreenDTO inventoryScreen(String warehouse) {
        String w = PpeRules.clip(warehouse, PpeRules.WAREHOUSE_CODE_MAX);
        if (w.isEmpty()) w = PpeRules.DEFAULT_WAREHOUSE;
        return new InventoryScreenDTO(w, movements.inventoryItems(w), movements.inventoryHistory(w));
    }

    /** a counted line already checked */
    record Counted(int materialId, int counted) {}

    /** an inventory: the stock of each counted item goes to the counted quantity (with a term) */
    @Transactional
    public InventoryResultDTO inventory(InventoryCountDTO b, PpeCaller caller) {
        String warehouse = PpeRules.clip(b.warehouse(), PpeRules.WAREHOUSE_CODE_MAX);
        if (ppe.warehouseName(warehouse, false) == null) throw new BusinessException("Escolha o almoxarifado.");
        List<Counted> items = countedItems(b.itemsOrEmpty());
        Map<Integer, PpeDAO.MaterialState> states =
                ppe.materialStates(items.stream().map(Counted::materialId).toList());
        for (Counted c : items)
            if (states.get(c.materialId()) == null
                    || !states.get(c.materialId()).controlsStock())
                throw new BusinessException("Algum item da contagem não controla estoque. Atualize a tela.");
        String offlineId = PpeRules.clipOrNull(b.offlineId(), PpeRules.OFFLINE_ID_MAX);
        if (offlineId != null) {
            PpeMovementDAO.InventoryRef already = movements.inventoryByOfflineId(offlineId);
            if (already != null)
                return new InventoryResultDTO(
                        already.id(), already.code(), null, true, "Inventário " + already.code() + " já recebido.");
        }
        int id = movements.insertInventory(
                warehouse, PpeRules.clipOrNull(b.notes(), PpeRules.NOTES_MAX), caller.login(), offlineId);
        String code = PpeRules.code(PpeRules.INVENTORY_PREFIX, id);
        int divergent = 0;
        for (Counted c : items) if (count(id, code, warehouse, c, caller.login())) divergent++;
        Instant when = offlineMoment(b.happenedAt(), caller);
        OffsetDateTime now = PpeRules.millis(when != null ? when.atOffset(java.time.ZoneOffset.UTC) : movements.now());
        movements.finishInventory(id, code, now, inventoryHash(id, warehouse, items, caller.login(), now));
        return new InventoryResultDTO(
                id,
                code,
                divergent,
                false,
                "Inventário " + code + " concluído: " + items.size() + " item(ns) contado(s), "
                        + (divergent != 0 ? divergent + " com diferença (estoque ajustado)" : "nenhuma diferença")
                        + ".");
    }

    static List<Counted> countedItems(List<InventoryCountItemDTO> input) {
        List<Counted> items = new ArrayList<>();
        for (InventoryCountItemDTO x : input)
            if (x != null && x.materialId() != null && x.materialId() != 0 && x.counted() != null && x.counted() >= 0)
                items.add(new Counted(x.materialId(), x.counted()));
        if (items.isEmpty()) throw new BusinessException("Informe a quantidade contada de pelo menos um item.");
        if (items.stream().map(Counted::materialId).distinct().count() != items.size())
            throw new BusinessException("Item repetido na contagem.");
        return items;
    }

    /** writes the counted line (system quantity locked) and adjusts the stock; true when it differed */
    private boolean count(int inventoryId, String code, String warehouse, Counted c, String user) {
        ppe.insertStockRowIfMissing(warehouse, c.materialId());
        Integer row = ppe.stockQuantity(warehouse, c.materialId(), true);
        int current = row == null ? 0 : row;
        movements.insertInventoryItem(inventoryId, c.materialId(), current, c.counted());
        if (c.counted() == current) return false;
        rules.adjustStock(new PpeService.StockMove(
                c.materialId(),
                warehouse,
                c.counted() - current,
                PpeStockTransactionType.INVENTORY.dbValue(),
                user,
                null,
                code + ": " + current + " -> " + c.counted(),
                null,
                false));
        return true;
    }

    private String inventoryHash(int id, String warehouse, List<Counted> items, String user, OffsetDateTime now) {
        String content = LegacyHashFormat.inventoryHashContent(
                id,
                warehouse,
                items.stream().map(c -> new int[] {c.materialId(), c.counted()}).toList(),
                user,
                now.toInstant());
        return HashUtils.sha256Hex(content);
    }

    /** the inventory term PDF */
    @Transactional(readOnly = true)
    public FileDTO inventoryTerm(int id) {
        PpeMovementDAO.InventoryRow v = movements.inventory(id);
        if (v == null) throw new NotFoundException("Inventário não encontrado.");
        return FileDTO.inline(pdf.inventory(v, movements.inventoryLines(id)), PDF, "inventario-" + v.code() + ".pdf");
    }

    /* ======================================================================= app request */

    /** a request made in the app by a materials manager: pending until the warehouse delivers it */
    @Transactional
    public MovementCreatedDTO appRequest(AppRequestDTO b, PpeCaller caller) {
        Integer person = b.personId();
        rules.checkEmployeeAccess(caller, person);
        if (person == null || ppe.personCompany(person, true).isEmpty())
            throw new NotFoundException("Colaborador não encontrado.");
        rules.managerName(person); // requests only from the panel or from a materials manager
        List<NewItem> items = requestItems(b.itemsOrEmpty());
        Map<Integer, PpeDAO.MaterialState> materials =
                ppe.materialStates(items.stream().map(NewItem::materialId).toList());
        if (items.stream()
                .anyMatch(it -> materials.get(it.materialId()) == null
                        || !materials.get(it.materialId()).active()))
            throw new BusinessException("Algum item não está mais disponível. Atualize a tela.");
        if (movements.pendingRequests(person) >= PpeRules.MAX_PENDING_APP_REQUESTS)
            throw new BusinessException("Você já tem 5 requisições aguardando entrega. Aguarde o almoxarifado.");
        Integer reason = ppe.defaultReason(PpeReasonType.DELIVERY.code(), 1);
        String notes = PpeRules.clip(b.notes(), PpeRules.NOTES_MAX);
        int id = movements.insertMovement(new PpeMovementDAO.NewMovement(
                PpeMovementType.DELIVERY.dbValue(),
                person,
                PpeRules.DEFAULT_WAREHOUSE,
                null,
                reason,
                notes.isEmpty() ? "Pedido pelo app" : notes,
                PpeRules.clip("app:" + caller.login(), PpeRules.LOGIN_MAX),
                null,
                null,
                false));
        movements.setCode(id, PpeRules.code(PpeRules.APP_REQUEST_PREFIX, id));
        for (NewItem it : items)
            movements.insertItem(
                    id,
                    it.materialId(),
                    it.quantity(),
                    materials.get(it.materialId()).unitPrice(),
                    null);
        return new MovementCreatedDTO(
                id, false, "Requisição enviada. Retire no almoxarifado: a entrega é confirmada com a sua foto.");
    }

    static List<NewItem> requestItems(List<AppRequestItemDTO> input) {
        List<NewItem> items = new ArrayList<>();
        for (AppRequestItemDTO x : input) {
            if (x == null || x.materialId() == null || x.materialId() == 0) continue;
            int q = Math.min(PpeRules.MAX_APP_REQUEST_QUANTITY, x.quantity() == null ? 0 : x.quantity());
            if (q > 0) items.add(new NewItem(x.materialId(), q, null));
        }
        if (items.isEmpty()) throw new BusinessException("Escolha pelo menos um item.");
        if (items.stream().map(NewItem::materialId).distinct().count() != items.size())
            throw new BusinessException("Item repetido na lista.");
        return items;
    }
}
