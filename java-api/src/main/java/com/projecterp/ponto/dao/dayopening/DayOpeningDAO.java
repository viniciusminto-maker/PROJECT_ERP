package com.projecterp.ponto.dao.dayopening;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.inline;

import com.projecterp.ponto.db.TenantDsl;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** the employees whose day is opened at midnight: not excluded and not dismissed, in the caller's tenant */
@Repository
@RequiredArgsConstructor
public class DayOpeningDAO {
    private final TenantDsl tenant;

    public List<Integer> activeEmployees() {
        return tenant.dsl()
                .select(HS_TB_01170.PK_ID_HS_TB_01170)
                .from(HS_TB_01170)
                .where(coalesce(HS_TB_01170.CK_EXCL_01170, inline(false)).isFalse())
                .and(coalesce(HS_TB_01170.CK_DESL_01170, inline(false)).isFalse())
                .orderBy(HS_TB_01170.PK_ID_HS_TB_01170)
                .fetch(HS_TB_01170.PK_ID_HS_TB_01170);
    }
}
