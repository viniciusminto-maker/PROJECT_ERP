package com.projecterp.ponto.dao.scope;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01310;

import com.projecterp.ponto.db.TenantDsl;
import java.util.Collection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/*
 * The lookups of the company scope check (legacy Auth.scope / ScopeDAO) for the jOOQ modules: how many of the given
 * persons are outside the caller's companies, and the company id of a company code.
 */
@Repository
@RequiredArgsConstructor
public class CompanyScopeDAO {
    private final TenantDsl tenant;

    /** persons among the ids whose company is empty or not one of the companies */
    public int countOutside(Collection<Integer> personIds, Collection<Integer> companyIds) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .fetchCount(
                        p,
                        p.PK_ID_HS_TB_01170
                                .in(personIds)
                                .and(p.FK_EMPR_HS_TB_01170.isNull().or(p.FK_EMPR_HS_TB_01170.notIn(companyIds))));
    }

    /** the id of the company with this code; null when there is none */
    public Integer companyIdByCode(int code) {
        return tenant.dsl()
                .select(HS_TB_01050.PK_ID_TB_01050)
                .from(HS_TB_01050)
                .where(HS_TB_01050.CD_COD_TB_01050.eq(code))
                .limit(1)
                .fetchOne(HS_TB_01050.PK_ID_TB_01050);
    }

    /** the employee of a punch row (hs_tb_01310); null when the punch does not exist */
    public Integer employeeOfPunch(long punchId) {
        return tenant.dsl()
                .select(HS_TB_01310.FK_FUNC_01170)
                .from(HS_TB_01310)
                .where(HS_TB_01310.PK_ID_01310.eq(punchId))
                .fetchOne(HS_TB_01310.FK_FUNC_01170);
    }
}
