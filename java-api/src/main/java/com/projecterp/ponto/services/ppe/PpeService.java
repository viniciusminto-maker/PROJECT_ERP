package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.dao.ppe.CaepiDAO;
import com.projecterp.ponto.dao.ppe.PpeDAO;
import com.projecterp.ponto.dao.ppe.PpeDAO.MaterialRow;
import com.projecterp.ponto.dtos.ppe.MaterialDTO;
import com.projecterp.ponto.enums.PpeMaterialType;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.EncryptUtils;
import com.projecterp.ponto.utils.FaceUtils;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/*
 * PPE rules used by several screens: the CA validity of a material (the official registry wins), the stock moves, the
 * face check of a term, the materials manager of the app and the access checks of the employee routes (company scope
 * and the employee credential of the device). No HTTP and no SQL: the DAOs do the database.
 */
@Service
@RequiredArgsConstructor
public class PpeService {
    private final PpeDAO ppe;
    private final CaepiService caepi;
    private final CompanyScopeService scope;

    /* ======================================================================= CA validity */

    /** the CA situation shown for a material or an item */
    public record CaState(String validUntil, String status, boolean official, boolean expired, Long daysLeft) {}

    /**
     * validity and status of a CA: the official registry (always current) wins; without it, what was saved. expired =
     * has a CA and a validity before today; daysLeft = days until the validity.
     */
    static CaState caState(
            String ca, LocalDate saved, String savedStatus, CaepiDAO.Validity official, LocalDate today) {
        LocalDate validity = official != null && official.validUntil() != null ? official.validUntil() : saved;
        String status = official != null && notBlank(official.status()) ? official.status() : savedStatus;
        boolean hasCa = notBlank(ca);
        return new CaState(
                validity == null ? null : validity.toString(),
                notBlank(status) ? status : null,
                official != null,
                hasCa && validity != null && validity.isBefore(today),
                validity == null ? null : ChronoUnit.DAYS.between(today, validity));
    }

    static boolean notBlank(String s) {
        return s != null && !s.isEmpty();
    }

    /** the official validity of the CAs of the rows */
    public Map<String, CaepiDAO.Validity> officialValidity(Collection<String> cas) {
        Set<String> set = new LinkedHashSet<>();
        for (String ca : cas) if (notBlank(ca)) set.add(ca);
        return set.isEmpty() ? Map.of() : caepi.validity(set);
    }

    /** the materials with their stock per warehouse and the current CA situation */
    public List<MaterialDTO> materials(List<MaterialRow> rows) {
        if (rows.isEmpty()) return List.of();
        Map<String, CaepiDAO.Validity> official =
                officialValidity(rows.stream().map(MaterialRow::caNumber).toList());
        Map<Integer, Map<String, Integer>> stock =
                ppe.stockByMaterial(rows.stream().map(MaterialRow::id).toList());
        LocalDate today = DateUtils.todayDate();
        List<MaterialDTO> out = new ArrayList<>();
        for (MaterialRow m : rows) {
            CaState ca = caState(
                    m.caNumber(),
                    m.caValidUntil(),
                    m.caStatus(),
                    notBlank(m.caNumber()) ? official.get(m.caNumber()) : null,
                    today);
            out.add(new MaterialDTO(
                    m.id(),
                    m.code(),
                    m.description(),
                    PpeMaterialType.fromStored(m.type()),
                    m.caNumber(),
                    ca.validUntil(),
                    ca.status(),
                    m.caManufacturer(),
                    m.caEquipment(),
                    m.replacementDays(),
                    m.unitPrice(),
                    m.minimumStock(),
                    m.maxRequest(),
                    m.controlsStock(),
                    m.active(),
                    m.hasPhoto(),
                    m.photoSource(),
                    m.stock(),
                    stock.getOrDefault(m.id(), Map.of()),
                    m.inCirculation(),
                    ca.official(),
                    ca.expired(),
                    ca.daysLeft()));
        }
        return out;
    }

    /* ======================================================================= stock */

    /** a stock move: delta in the warehouse, the transaction type and the movement it belongs to */
    public record StockMove(
            int materialId,
            String warehouse,
            int delta,
            String type,
            String user,
            Integer movementId,
            String notes,
            String destinationWarehouse,
            boolean refuseNegative) {}

    /**
     * moves the stock (inside the caller's transaction) and writes the transaction; a material that does not control
     * stock only gets the transaction. refuseNegative = the settings lock: no stock, no delivery.
     */
    public void adjustStock(StockMove move) {
        PpeDAO.StockControl m = ppe.stockControl(move.materialId());
        if (m == null) throw new BusinessException("Material não encontrado.");
        if (m.controlsStock()) {
            ppe.insertStockRowIfMissing(move.warehouse(), move.materialId());
            int now = ppe.addStock(move.warehouse(), move.materialId(), move.delta());
            if (now < 0 && move.refuseNegative())
                throw new BusinessException("Sem estoque de " + m.description() + " no almoxarifado " + move.warehouse()
                        + " (faltam " + PpeRules.quantity(-now) + ").");
        }
        ppe.insertTransaction(new PpeDAO.Transaction(
                move.materialId(),
                move.warehouse(),
                move.destinationWarehouse(),
                move.type(),
                move.delta(),
                move.user(),
                move.movementId(),
                move.notes()));
    }

    /* ======================================================================= face check of a term */

    /** result of the face check: similarity percentage, matched or not and why not */
    public record Verification(Double similarity, boolean verified, String warning) {}

    /**
     * The face read in the photo against the registration, WITHOUT a lock: a face that does not match also completes the
     * movement and the term says so.
     */
    public Verification verifyFace(int personId, List<Double> descriptor) {
        double[] target = FaceUtils.normalize(toArray(descriptor));
        if (target == null || target.length != Constants.FACE_DESCRIPTOR_SIZE)
            return new Verification(null, false, "rosto não lido na foto");
        String cpf = ppe.cpfOf(personId);
        List<double[]> registered = descriptors(ppe.faceDescriptors(personId, cpf));
        if (registered.isEmpty()) return new Verification(null, false, "colaborador sem face cadastrada");
        double dist = Double.POSITIVE_INFINITY;
        for (double[] d : registered) dist = Math.min(dist, FaceUtils.euclid(target, d));
        double similarity = PpeRules.similarityPercent(dist);
        if (dist > FaceUtils.LIMIT)
            return new Verification(
                    similarity, false, "rosto não confere com o cadastro (" + PpeRules.percent(similarity) + "%)");
        double other = nearestOther(target, personId, cpf);
        if (other - dist < FaceUtils.MARGIN)
            return new Verification(similarity, false, "rosto parecido com outra pessoa cadastrada");
        return new Verification(similarity, true, null);
    }

    private double nearestOther(double[] target, int personId, String cpf) {
        double best = Double.POSITIVE_INFINITY;
        for (PpeDAO.OtherFace o : ppe.othersFaces(personId, cpf))
            for (double[] d : descriptors(List.of(o.descriptors()))) best = Math.min(best, FaceUtils.euclid(target, d));
        return best;
    }

    /** the normalized descriptors stored as json ([128 numbers] or [[128], ...]) */
    static List<double[]> descriptors(List<String> stored) {
        List<double[]> out = new ArrayList<>();
        for (String json : stored) {
            List<double[]> ds = FaceUtils.parseDescriptors(json);
            if (ds == null) continue;
            for (double[] d : ds) {
                double[] n = FaceUtils.normalize(d);
                if (n != null) out.add(n);
            }
        }
        return out;
    }

    static double[] toArray(List<Double> l) {
        if (l == null) return new double[0];
        double[] a = new double[l.size()];
        for (int i = 0; i < a.length; i++) a[i] = l.get(i) == null ? Double.NaN : l.get(i);
        return a;
    }

    /** the registered face photo (JPEG/PNG bytes) for the term; null without one */
    public byte[] registeredPhoto(int personId) {
        String face = ppe.registeredFace(personId);
        if (face == null || face.isEmpty()) return null;
        return EncryptUtils.decodeLenient(face.replaceFirst("^data:[^,]+,", ""));
    }

    /* ======================================================================= materials manager (app) */

    /** the materials manager of the app; 403 when the person is not one */
    public String managerName(Integer managerId) {
        String name = managerId == null || managerId == 0 ? null : ppe.managerName(managerId);
        if (name == null)
            throw new ForbiddenException(
                    "Só gestor de materiais usa o almoxarifado pelo app (marque em Cadastros > Pessoas).",
                    "PPE_MANAGER_REQUIRED");
        return name;
    }

    /** the caller as the manager of the app ("gestor <name>" in what is written) */
    public PpeCaller asManager(PpeCaller caller, Integer managerId) {
        return caller.asManager(managerName(managerId));
    }

    /* ======================================================================= access of the employee routes */

    /**
     * The employee asked by a device or a restricted user: the shared CompanyScopeService rule (the person in the
     * caller's companies, 403 COMPANY_FORBIDDEN; a device with the employee credential covering the person, 403).
     */
    public void checkEmployeeAccess(PpeCaller caller, Integer personId) {
        if (personId == null || personId <= 0) return; // no employee asked: the route answers 404
        scope.checkEmployee(caller.credentials(), personId);
    }
}
