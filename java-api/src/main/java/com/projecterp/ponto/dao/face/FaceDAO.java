package com.projecterp.ponto.dao.face;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.FACES;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01175;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.falseCondition;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.Field;
import org.springframework.stereotype.Repository;

/*
 * Face registrations (table faces, keyed by the person id as text) and the CPF link between the records of the same
 * person (double link, hs_tb_01175) in the session's tenant. jOOQ only; the transaction is the service's.
 */
@Repository
@RequiredArgsConstructor
public class FaceDAO {
    private final TenantDsl tenant;

    /** a stored face: whose registration it is (person id as stored), the descriptors JSON, registration samples */
    public record FaceRow(String personKey, String descriptorJson, Integer registrationSamples) {}

    /** another person's face */
    public record OtherFaceRow(String personKey, String name, String descriptorJson) {}

    /** the CPF key (last 11 digits) of a person's document; null when there is none */
    public String cpfKey(int personId) {
        return tenant.dsl()
                .select(PersonConditions.cpfKey(HS_TB_01175.DS_CPF_NUMERO))
                .from(HS_TB_01175)
                .where(HS_TB_01175.FK_ID_TB_01170.eq(personId))
                .limit(1)
                .fetchOne(0, String.class);
    }

    /** the record is a double link whose CPF key is the given one (null/short key = no link) */
    private static Condition sameCpfLink(Field<String> cpfColumn, String cpfKey) {
        if (cpfKey == null || cpfKey.length() != 11) return falseCondition();
        return coalesce(HS_TB_01170.CK_DPLV_HS_TB_01170, inline(false))
                .isTrue()
                .and(PersonConditions.cpfKey(cpfColumn).eq(cpfKey));
    }

    /** faces of the OTHER persons (not the person itself nor, in a double link, the records of the same CPF) */
    public List<OtherFaceRow> othersFaces(int personId, String cpfKey) {
        var d = HS_TB_01175;
        return tenant.dsl()
                .select(FACES.FK_ID_HS_TB_01170, HS_TB_01170.DS_NOME_HS_TB_01170, FACES.FACE_DESCRIPTOR)
                .from(FACES)
                .join(HS_TB_01170)
                .on(PersonConditions.personKey(HS_TB_01170.PK_ID_HS_TB_01170).eq(FACES.FK_ID_HS_TB_01170))
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(HS_TB_01170.PK_ID_HS_TB_01170))
                .where(FACES.FACE_DESCRIPTOR.isNotNull())
                .and(FACES.FK_ID_HS_TB_01170.ne(String.valueOf(personId)))
                .and(coalesce(HS_TB_01170.CK_EXCL_01170, inline(false)).isFalse())
                .and(sameCpfLink(d.DS_CPF_NUMERO, cpfKey).not())
                .fetch(r -> new OtherFaceRow(r.value1(), r.value2(), r.value3()));
    }

    /** the face registration of the person or, failing that, of a double link with the same CPF (its own first) */
    public FaceRow enrolledFace(int personId, String cpfKey) {
        var d = HS_TB_01175;
        String key = String.valueOf(personId);
        Condition own = FACES.FK_ID_HS_TB_01170.eq(key);
        return tenant.dsl()
                .select(FACES.FK_ID_HS_TB_01170, FACES.FACE_DESCRIPTOR, FACES.NM_AMOSTRAS_BASE)
                .from(FACES)
                .join(HS_TB_01170)
                .on(PersonConditions.personKey(HS_TB_01170.PK_ID_HS_TB_01170).eq(FACES.FK_ID_HS_TB_01170))
                .leftJoin(d)
                .on(d.FK_ID_TB_01170.eq(HS_TB_01170.PK_ID_HS_TB_01170))
                .where(FACES.FACE_DESCRIPTOR.isNotNull())
                .and(own.or(sameCpfLink(d.DS_CPF_NUMERO, cpfKey)))
                .orderBy(when(own, inline(0)).otherwise(inline(1)))
                .limit(1)
                .fetchOne(r -> new FaceRow(r.value1(), r.value2(), r.value3()));
    }

    public void updateDescriptor(String personKey, String descriptorJson) {
        tenant.dsl()
                .update(FACES)
                .set(FACES.FACE_DESCRIPTOR, descriptorJson)
                .where(FACES.FK_ID_HS_TB_01170.eq(personKey))
                .execute();
    }
}
