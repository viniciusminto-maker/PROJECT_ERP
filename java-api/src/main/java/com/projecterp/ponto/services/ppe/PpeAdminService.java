package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeDAO.MaterialRow;
import com.projecterp.ponto.dao.ppe.PpeDAO.MaterialValues;
import com.projecterp.ponto.dao.ppe.PpeMovementDAO;
import com.projecterp.ponto.dtos.common.MessageDTO;
import com.projecterp.ponto.dtos.common.SaveResultDTO;
import com.projecterp.ponto.dtos.ppe.CaDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeFileDTO;
import com.projecterp.ponto.dtos.ppe.EmployeeSummaryDTO;
import com.projecterp.ponto.dtos.ppe.FileDTO;
import com.projecterp.ponto.dtos.ppe.JobTitleDTO;
import com.projecterp.ponto.dtos.ppe.ManagerDTO;
import com.projecterp.ponto.dtos.ppe.ManagerSavedDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.dtos.ppe.MaterialDetailDTO;
import com.projecterp.ponto.dtos.ppe.MaterialPhotoResultDTO;
import com.projecterp.ponto.dtos.ppe.MaterialPhotoSaveDTO;
import com.projecterp.ponto.dtos.ppe.MaterialSaveDTO;
import com.projecterp.ponto.dtos.ppe.PossessionDTO;
import com.projecterp.ponto.dtos.ppe.PpeSettingsDTO;
import com.projecterp.ponto.dtos.ppe.ProfileDTO;
import com.projecterp.ponto.dtos.ppe.ProfileItemDTO;
import com.projecterp.ponto.dtos.ppe.ProfileMaterialInputDTO;
import com.projecterp.ponto.dtos.ppe.ProfileSaveDTO;
import com.projecterp.ponto.dtos.ppe.SettingsSaveDTO;
import com.projecterp.ponto.dtos.ppe.StockEntryDTO;
import com.projecterp.ponto.dtos.ppe.StockEntryItemDTO;
import com.projecterp.ponto.dtos.ppe.SupportDTO;
import com.projecterp.ponto.dtos.ppe.WarehouseSaveDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.enums.PpeStockTransactionType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * PPE registrations: materials (with the official CA check and the photo), profiles by job title, warehouses, settings,
 * stock entries, the employee file and the materials managers. Business rules only, no HTTP.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PpeAdminService {
    /** error code of a CA that is not in the official registry (the app offers to save it as manual) */
    public static final String CA_OUTSIDE_OFFICIAL_BASE = "CA_OUTSIDE_OFFICIAL_BASE";

    /** the photo link of an equipment on ConsultaCA: /files/fotos_ca/<CA>-<n>.<jpg|png|webp> */
    private static final Pattern CONSULTA_CA_PHOTO =
            Pattern.compile("^/files/fotos_ca/(\\d+)-\\d+\\.(jpe?g|png|webp)$", Pattern.CASE_INSENSITIVE);

    private static final Pattern CONSULTA_CA_HOST =
            Pattern.compile("^(www\\.)?consultaca\\.com$", Pattern.CASE_INSENSITIVE);
    private static final Pattern IMAGE_DATA_URL =
            Pattern.compile("^data:(image/(?:jpeg|png|webp));base64,([A-Za-z0-9+/=]+)$");

    private final PpeDAO ppe;
    private final PpeMovementDAO movements;
    private final PpeService rules;
    private final CaepiService caepi;

    /* ======================================================================= materials */

    /** active materials (all = also the inactive ones) */
    @Transactional(readOnly = true)
    public List<MaterialDTO> materials(boolean all) {
        return rules.materials(ppe.materials(all));
    }

    @Transactional(readOnly = true)
    public MaterialDetailDTO material(int id) {
        MaterialRow m = ppe.material(id);
        if (m == null) throw new NotFoundException("Material não encontrado.");
        CaDTO official = PpeService.notBlank(m.caNumber()) ? caepi.find(m.caNumber()) : null;
        return new MaterialDetailDTO(rules.materials(List.of(m)).getFirst(), ppe.materialStock(id), official);
    }

    /** the photo of a material (onlyActive: the app does not show an inactive material); 404 without one */
    @Transactional(readOnly = true)
    public FileDTO materialPhoto(int id, boolean onlyActive, String cacheControl) {
        PpeDAO.Photo p = ppe.materialPhoto(id, onlyActive);
        if (p == null || p.bytes() == null) throw new NotFoundException("Material sem foto.");
        return FileDTO.cached(p.bytes(), p.contentType() == null ? "image/jpeg" : p.contentType(), cacheControl);
    }

    @Transactional
    public SaveResultDTO createMaterial(MaterialSaveDTO body) {
        int id = ppe.insertMaterial(materialValues(body, 0));
        return new SaveResultDTO(id, "Material cadastrado.");
    }

    @Transactional
    public SaveResultDTO updateMaterial(int id, MaterialSaveDTO body) {
        if (!ppe.updateMaterial(id, materialValues(body, id))) throw new NotFoundException("Material não encontrado.");
        return new SaveResultDTO(id, "Material atualizado.");
    }

    /**
     * The material as it is saved: code and description required (description in upper case), the code unique, a CA has
     * to be in the official registry (or marked as manual); the registry's validity, status, manufacturer and equipment
     * win over what was typed.
     */
    MaterialValues materialValues(MaterialSaveDTO b, int id) {
        String code = PpeRules.clip(b.code(), PpeRules.CODE_MAX);
        String description = PpeRules.upper(PpeRules.clip(b.description(), PpeRules.DESCRIPTION_MAX));
        if (code.isEmpty()) throw new BusinessException("Informe o código do material.");
        if (description.isEmpty()) throw new BusinessException("Informe a descrição do material.");
        if (ppe.otherMaterialWithCode(code, id))
            throw new ConflictException("Já existe um material com o código " + code + ".", "DUPLICATED");
        String ca = PpeRules.caNumber(b.caNumber());
        CaDTO official = ca == null ? null : caepi.find(ca);
        if (ca != null && official == null && !Boolean.TRUE.equals(b.caManual()))
            throw new BusinessException(
                    "O CA " + ca + " não está na base oficial do Ministério do Trabalho. Confira o"
                            + " número ou marque \"CA fora da base oficial\".",
                    CA_OUTSIDE_OFFICIAL_BASE);
        LocalDate typedValidity = DateUtils.parseIsoOrNull(b.caValidUntil());
        String manufacturer = PpeRules.clipOrNull(b.caManufacturer(), PpeRules.DESCRIPTION_MAX);
        int replacement = Math.max(0, b.replacementDays() == null ? 0 : b.replacementDays());
        int maxRequest = Math.max(0, b.maxRequest() == null ? 0 : b.maxRequest());
        return new MaterialValues(
                code,
                description,
                PpeMaterialType.storedOf(b.type()),
                ca,
                official != null && official.validUntil() != null
                        ? LocalDate.parse(official.validUntil())
                        : typedValidity,
                official != null && PpeService.notBlank(official.status())
                        ? official.status()
                        : ca != null ? "INFORMADO" : null,
                official != null && PpeService.notBlank(official.manufacturer())
                        ? official.manufacturer()
                        : manufacturer,
                official == null ? null : emptyToNull(official.equipment()),
                official == null ? null : emptyToNull(official.description()),
                official != null ? PpeRules.millis(OffsetDateTime.now(Constants.ZONE)) : null,
                replacement != 0 ? replacement : null,
                b.unitPrice() == null ? null : b.unitPrice().max(BigDecimal.ZERO),
                Math.max(0, b.minimumStock() == null ? 0 : b.minimumStock()),
                maxRequest != 0 ? maxRequest : null,
                !Boolean.FALSE.equals(b.controlsStock()),
                !Boolean.FALSE.equals(b.active()));
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    /** the photo of a material: the link of the equipment PHOTO on ConsultaCA, or an image from the screen */
    @Transactional
    public MaterialPhotoResultDTO saveMaterialPhoto(int id, MaterialPhotoSaveDTO b) {
        String ca = ppe.materialCa(id);
        if (ca == null) throw new NotFoundException("Material não encontrado.");
        Image image = b.url() != null && !b.url().isBlank() ? fromConsultaCa(b.url(), ca) : fromDataUrl(b);
        if (image.bytes().length < PpeRules.MIN_MATERIAL_PHOTO_BYTES || image.bytes().length > PpeRules.MAX_PHOTO_BYTES)
            throw new BusinessException("Imagem vazia ou grande demais (máx. 4 MB).");
        ppe.saveMaterialPhoto(id, image.bytes(), image.contentType(), image.source());
        return new MaterialPhotoResultDTO("Foto do material salva.", image.source());
    }

    record Image(byte[] bytes, String contentType, String source) {}

    /** only https://consultaca.com/files/fotos_ca/<CA>-n.ext of the material's own CA; no redirects followed */
    Image fromConsultaCa(String link, String materialCa) {
        URI u = consultaCaUri(link);
        Matcher m = CONSULTA_CA_PHOTO.matcher(u.getRawPath() == null ? "" : u.getRawPath());
        String host = u.getHost() == null ? "" : u.getHost();
        if (!"https".equalsIgnoreCase(u.getScheme())
                || !CONSULTA_CA_HOST.matcher(host).matches()
                || !m.find())
            throw new BusinessException("Use o link da FOTO do equipamento no ConsultaCA (clique com o botão direito"
                    + " na foto > Copiar endereço da imagem).");
        if (!materialCa.isEmpty() && !Objects.equals(PpeRules.caNumber(m.group(1)), materialCa))
            throw new BusinessException(
                    "Essa foto é do CA " + m.group(1) + ", mas o material é do CA " + materialCa + ".");
        HttpResponse<byte[]> r = fetch(u);
        String type = r.headers().firstValue("content-type").orElse("");
        if (r.statusCode() < 200 || r.statusCode() > 299 || !type.startsWith("image/"))
            throw new BusinessException("Não foi possível baixar a foto do ConsultaCA.");
        return new Image(r.body(), type, "consultaca");
    }

    private static URI consultaCaUri(String link) {
        try {
            URI u = new URI(link.strip());
            if (u.getScheme() == null) throw new BusinessException("Link inválido.");
            return u;
        } catch (URISyntaxException e) {
            throw new BusinessException("Link inválido.");
        }
    }

    /** GET without following redirects (only the ConsultaCA host itself answers) */
    private static HttpResponse<byte[]> fetch(URI u) {
        try (HttpClient http = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Constants.HTTP_CONNECT_TIMEOUT)
                .build()) {
            return http.send(
                    HttpRequest.newBuilder(u)
                            .timeout(Constants.HTTP_REQUEST_TIMEOUT)
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofByteArray());
        } catch (IOException e) {
            log.warn("[ppe] ConsultaCA photo: {}", e.getMessage());
            throw new BusinessException("Não foi possível baixar a foto do ConsultaCA.");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("Não foi possível baixar a foto do ConsultaCA.");
        }
    }

    static Image fromDataUrl(MaterialPhotoSaveDTO b) {
        Matcher x = IMAGE_DATA_URL.matcher(b.dataUrl() == null ? "" : b.dataUrl());
        if (!x.find()) throw new BusinessException("Envie uma imagem JPG, PNG ou WEBP.");
        return new Image(
                EncryptUtils.decodeLenient(x.group(2)),
                x.group(1),
                Boolean.TRUE.equals(b.camera()) ? "camera" : "arquivo");
    }

    /* ======================================================================= job titles, profiles */

    @Transactional(readOnly = true)
    public List<JobTitleDTO> jobTitles() {
        return ppe.jobTitles();
    }

    @Transactional(readOnly = true)
    public List<ProfileDTO> profiles() {
        var materialsOf = ppe.profileMaterials();
        var jobTitlesOf = ppe.profileJobTitles();
        return ppe.profiles().stream()
                .map(p -> new ProfileDTO(
                        p.id(),
                        p.code(),
                        p.description(),
                        p.active(),
                        materialsOf.stream()
                                .filter(x -> x.profileId() == p.id())
                                .toList(),
                        jobTitlesOf.stream()
                                .filter(x -> x.profileId() == p.id())
                                .toList()))
                .toList();
    }

    /** a profile line already checked */
    record ProfileMaterial(int materialId, int quantity, Integer replacementDays) {}

    /** saves the profile and REPLACES its materials and job titles */
    @Transactional
    public SaveResultDTO saveProfile(ProfileSaveDTO b) {
        int id = b.id() == null ? 0 : b.id();
        String code = PpeRules.clip(b.code(), PpeRules.CODE_MAX);
        String description = PpeRules.upper(PpeRules.clip(b.description(), PpeRules.DESCRIPTION_MAX));
        if (code.isEmpty() || description.isEmpty())
            throw new BusinessException("Informe código e descrição do perfil.");
        List<ProfileMaterial> materials = profileMaterials(b.materialsOrEmpty());
        Set<Integer> jobTitles = new LinkedHashSet<>();
        for (Integer c : b.jobTitleIdsOrEmpty()) if (c != null && c != 0) jobTitles.add(c);
        if (ppe.otherProfileWithCode(code, id))
            throw new ConflictException("Já existe um perfil com o código " + code + ".", "DUPLICATED");
        if (id != 0) {
            if (!ppe.updateProfile(id, code, description, !Boolean.FALSE.equals(b.active())))
                throw new NotFoundException("Perfil não encontrado.");
        } else id = ppe.insertProfile(code, description);
        ppe.deleteProfileMaterials(id);
        for (ProfileMaterial m : materials)
            ppe.insertProfileMaterial(id, m.materialId(), m.quantity(), m.replacementDays());
        ppe.deleteProfileJobTitles(id);
        for (int c : jobTitles) ppe.insertProfileJobTitle(id, c);
        return new SaveResultDTO(id, "Perfil de materiais salvo.");
    }

    static List<ProfileMaterial> profileMaterials(List<ProfileMaterialInputDTO> input) {
        List<ProfileMaterial> out = new ArrayList<>();
        for (ProfileMaterialInputDTO x : input) {
            if (x == null || x.materialId() == null || x.materialId() == 0) continue;
            int quantity = Math.max(1, x.quantity() == null ? 1 : x.quantity());
            int days = Math.max(0, x.replacementDays() == null ? 0 : x.replacementDays());
            out.add(new ProfileMaterial(x.materialId(), quantity, days != 0 ? days : null));
        }
        return out;
    }

    /* ======================================================================= warehouses, settings */

    @Transactional(readOnly = true)
    public SupportDTO support() {
        return new SupportDTO(ppe.warehouses(), ppe.reasons(), ppe.settings(), caepi.statusOrNull());
    }

    @Transactional
    public MessageDTO saveWarehouse(WarehouseSaveDTO b) {
        String code = PpeRules.clip(b.code(), PpeRules.WAREHOUSE_CODE_MAX);
        String description = PpeRules.upper(PpeRules.clip(b.description(), PpeRules.WAREHOUSE_NAME_MAX));
        if (code.isEmpty() || description.isEmpty())
            throw new BusinessException("Informe código e nome do almoxarifado.");
        ppe.saveWarehouse(code, description, !Boolean.FALSE.equals(b.active()));
        return new MessageDTO("Almoxarifado salvo.");
    }

    /** empty texts go back to the default text; the alert days within their ranges */
    @Transactional
    public MessageDTO saveSettings(SettingsSaveDTO b) {
        ppe.saveSettings(new PpeSettingsDTO(
                PpeRules.clipOrNull(b.deliveryText(), PpeRules.TERM_TEXT_MAX),
                PpeRules.clipOrNull(b.returnText(), PpeRules.TERM_TEXT_MAX),
                PpeRules.clipOrNull(b.transferText(), PpeRules.TERM_TEXT_MAX),
                PpeRules.clipOrNull(b.disposalText(), PpeRules.TERM_TEXT_MAX),
                PpeRules.clamp(
                        b.caAlertDays() == null ? PpeRules.DEFAULT_CA_ALERT_DAYS : b.caAlertDays(),
                        PpeRules.CA_ALERT_DAYS_MIN,
                        PpeRules.CA_ALERT_DAYS_MAX),
                PpeRules.clamp(
                        b.replacementAlertDays() == null
                                ? PpeRules.DEFAULT_REPLACEMENT_ALERT_DAYS
                                : b.replacementAlertDays(),
                        0,
                        PpeRules.REPLACEMENT_ALERT_DAYS_MAX),
                Boolean.TRUE.equals(b.blocksWithoutStock())));
        return new MessageDTO("Parâmetros salvos.");
    }

    /* ======================================================================= stock entry */

    /** stock entry (purchase) or adjustment to the counted quantity */
    @Transactional
    public MessageDTO stockEntry(StockEntryDTO b, PpeCaller caller) {
        String warehouse = PpeRules.clip(b.warehouse(), PpeRules.WAREHOUSE_CODE_MAX);
        boolean adjustment = Boolean.TRUE.equals(b.adjustment());
        if (ppe.warehouseName(warehouse, false) == null) throw new BusinessException("Escolha o almoxarifado.");
        List<StockEntryItemDTO> items = new ArrayList<>();
        for (StockEntryItemDTO x : b.itemsOrEmpty())
            if (x != null
                    && x.materialId() != null
                    && x.materialId() != 0
                    && x.quantity() != null
                    && (adjustment ? x.quantity() >= 0 : x.quantity() > 0)) items.add(x);
        if (items.isEmpty())
            throw new BusinessException(
                    adjustment
                            ? "Informe a quantidade contada de pelo menos um item."
                            : "Informe pelo menos um item com quantidade.");
        String notes = PpeRules.clip(b.notes(), PpeRules.NOTES_MAX);
        for (StockEntryItemDTO it : items) {
            if (adjustment) adjustTo(warehouse, it, notes, caller.login());
            else enter(warehouse, it, notes, caller.login());
        }
        return new MessageDTO(
                adjustment ? "Inventário ajustado." : "Entrada de " + items.size() + " item(ns) no estoque.");
    }

    private void adjustTo(String warehouse, StockEntryItemDTO it, String notes, String user) {
        Integer row = ppe.stockQuantity(warehouse, it.materialId(), false);
        int current = row == null ? 0 : row;
        if (it.quantity() == current) return;
        rules.adjustStock(new PpeService.StockMove(
                it.materialId(),
                warehouse,
                it.quantity() - current,
                PpeStockTransactionType.ADJUSTMENT.dbValue(),
                user,
                null,
                notes.isEmpty() ? "Inventário: " + current + " -> " + it.quantity() : notes,
                null,
                false));
    }

    private void enter(String warehouse, StockEntryItemDTO it, String notes, String user) {
        rules.adjustStock(new PpeService.StockMove(
                it.materialId(),
                warehouse,
                it.quantity(),
                PpeStockTransactionType.STOCK_IN.dbValue(),
                user,
                null,
                notes.isEmpty() ? null : notes,
                null,
                false));
        if (it.unitPrice() != null && it.unitPrice().signum() > 0) ppe.setUnitPrice(it.materialId(), it.unitPrice());
    }

    /* ======================================================================= employees */

    /** active employees of the caller's companies by name or badge */
    @Transactional(readOnly = true)
    public List<EmployeeSummaryDTO> employees(String q, PpeCaller caller) {
        return ppe.employees(PpeRules.clip(q, PpeRules.SEARCH_MAX), caller.companyIds());
    }

    /** the PPE file of an employee; 404 when missing or of another company */
    @Transactional(readOnly = true)
    public EmployeeFileDTO employeeFile(int personId, PpeCaller caller) {
        PpeDAO.PersonRow p = ppe.person(personId);
        if (p == null || !caller.canReachCompany(p.companyId()))
            throw new NotFoundException("Colaborador não encontrado.");
        List<PossessionDTO> possession = movements.possession(personId);
        List<ProfileItemDTO> profile = ppe.personProfile(personId);
        Set<Integer> ids = new LinkedHashSet<>();
        profile.forEach(x -> ids.add(x.materialId()));
        possession.forEach(x -> ids.add(x.materialId()));
        return new EmployeeFileDTO(
                new EmployeeDTO(
                        p.personId(),
                        p.name(),
                        p.badge(),
                        p.jobTitle(),
                        p.jobTitleId(),
                        p.company(),
                        p.companyId(),
                        ppe.hasFace(personId)),
                profile,
                possession,
                rules.materials(ppe.materialsByIds(ids)),
                movements.history(personId, false));
    }

    /* ======================================================================= materials managers */

    @Transactional(readOnly = true)
    public boolean isManager(int personId) {
        return ppe.isManager(personId);
    }

    @Transactional
    public ManagerSavedDTO setManager(int personId, boolean manager, PpeCaller caller) {
        if (ppe.personCompany(personId, false).isEmpty()) throw new NotFoundException("Colaborador não encontrado.");
        if (manager) ppe.addManager(personId, caller.login());
        else ppe.removeManager(personId);
        return new ManagerSavedDTO(
                manager,
                manager
                        ? "Agora é gestor de materiais: faz requisições e entregas pelo app."
                        : "Não é mais gestor de materiais.");
    }

    @Transactional(readOnly = true)
    public List<ManagerDTO> managers() {
        return ppe.managers();
    }
}
