package com.projecterp.ponto.dao.log;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01981;
import static org.jooq.impl.DSL.currentLocalDateTime;

import com.projecterp.ponto.db.TenantDsl;
import com.projecterp.ponto.security.CredentialsDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/*
 * Operations log of the Saturno (hs_tb_01981) for the jOOQ modules: the same row the legacy log always wrote, with the
 * real login and IP of the request (ds_login_api, ds_ip_api). fk_idu_tb_01030 stays '1' (the Saturno user table has no
 * API users; pending decision, see ADR-004).
 */
@Repository
@RequiredArgsConstructor
public class AuditDAO {
    private static final String SATURNO_USER = "1";

    private final TenantDsl tenant;

    /** type I/U/D/C, table or routine, observation */
    public void log(CredentialsDTO who, String type, String table, String observation) {
        tenant.dsl()
                .insertInto(HS_TB_01981)
                .set(HS_TB_01981.FK_IDU_TB_01030, SATURNO_USER)
                .set(HS_TB_01981.DS_TIP_TB_01981, type)
                .set(HS_TB_01981.DS_TAB_TB_01981, table)
                .set(HS_TB_01981.DS_OBS_TB_01981, observation)
                .set(HS_TB_01981.DT_DATA_TB_01981, currentLocalDateTime())
                .set(HS_TB_01981.DS_LOGIN_API, who.login())
                .set(HS_TB_01981.DS_IP_API, who.clientIp())
                .execute();
    }
}
