package com.projecterp.ponto.dao.credential;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.model.FaceSimilarity;
import com.projecterp.ponto.utils.CpfUtils;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/*
 * Registered faces (faces.face_descriptor: one descriptor or a list of them, JSON) and the links of the same person by
 * CPF (hs_tb_01175) in the session's tenant. jOOQ only (TenantDsl).
 */
@Repository
@RequiredArgsConstructor
public class FacesDAO {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int CPF_LENGTH = 11;

    private final TenantDsl tenant;

    /** the registered descriptors of the employee (empty = no face) */
    public List<double[]> ofEmployee(long pk) {
        String stored = tenant.dsl()
                .select(FACES.FACE_DESCRIPTOR)
                .from(FACES)
                .where(FACES.FK_ID_HS_TB_01170.eq(String.valueOf(pk)))
                .and(FACES.FACE_DESCRIPTOR.isNotNull())
                .limit(1)
                .fetchOne(FACES.FACE_DESCRIPTOR);
        return descriptors(stored);
    }

    /**
     * Same person = same CPF (the last 11 digits; a 12-digit link number keeps its CPF part). A fake CPF (all digits
     * equal) links nobody (review C5), and a dismissed or deleted link does not enter the credential.
     */
    public Set<Long> samePerson(long pk, List<Long> pks) {
        String cpf = tenant.dsl()
                .select(HS_TB_01175.DS_CPF_NUMERO)
                .from(HS_TB_01175)
                .where(HS_TB_01175.FK_ID_TB_01170.eq((int) pk))
                .limit(1)
                .fetchOne(HS_TB_01175.DS_CPF_NUMERO);
        String key = CpfUtils.last11(cpf);
        Set<Long> out = new LinkedHashSet<>();
        if (key.length() != CPF_LENGTH || key.chars().distinct().count() == 1) return out;
        var d = HS_TB_01175;
        var p = HS_TB_01170;
        tenant.dsl()
                .select(d.FK_ID_TB_01170, d.DS_CPF_NUMERO)
                .from(d)
                .join(p)
                .on(p.PK_ID_HS_TB_01170.eq(d.FK_ID_TB_01170))
                .where(d.FK_ID_TB_01170.in(pks.stream().map(Long::intValue).toList()))
                .and(PersonConditions.activePerson(p))
                .fetch()
                .forEach(r -> {
                    if (key.equals(CpfUtils.last11(r.value2())))
                        out.add(r.value1().longValue());
                });
        return out;
    }

    /** "[128 numbers]" or "[[128], [128]...]" -> the descriptors (empty when none is readable) */
    static List<double[]> descriptors(String stored) {
        List<double[]> out = new ArrayList<>();
        if (stored == null || stored.isBlank()) return out;
        JsonNode root;
        try {
            root = JSON.readTree(stored);
        } catch (RuntimeException e) {
            return out;
        }
        if (!root.isArray() || root.isEmpty()) return out;
        if (root.get(0).isNumber()) {
            double[] one = vector(root);
            if (one != null) out.add(one);
            return out;
        }
        for (JsonNode n : root) {
            double[] v = n.isArray() ? vector(n) : null;
            if (v != null) out.add(v);
        }
        return out;
    }

    private static double[] vector(JsonNode n) {
        if (n.size() != FaceSimilarity.DESCRIPTOR_SIZE) return null;
        double[] d = new double[n.size()];
        for (int i = 0; i < d.length; i++) d[i] = n.get(i).asDouble();
        return d;
    }
}
