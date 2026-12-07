package com.projecterp.ponto.dao.ai;

import static com.projecterp.ponto.jooq.entities.master.Tables.IA_AUDITORIA_API;

import com.projecterp.ponto.db.MasterDsl;
import com.projecterp.ponto.dtos.ai.AiDTO;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jooq.JSONB;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/* The audit of the Maya conversations (ia_auditoria_api, master database): insert and the last 200. */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AiAuditDAO {
    private static final int LIST_LIMIT = 200;

    private final MasterDsl master;
    private final JsonMapper json;

    /** a conversation turn; actions is the JSON of the actions proposed (or null) */
    public record Turn(
            String login,
            String tenant,
            String screen,
            String question,
            String answer,
            String tools,
            String actions,
            boolean error) {}

    public void insert(Turn t) {
        master.dsl()
                .insertInto(IA_AUDITORIA_API)
                .set(IA_AUDITORIA_API.DS_LOGIN, t.login())
                .set(IA_AUDITORIA_API.DS_TENANT, t.tenant())
                .set(IA_AUDITORIA_API.DS_TELA, t.screen())
                .set(IA_AUDITORIA_API.DS_PERGUNTA, t.question())
                .set(IA_AUDITORIA_API.DS_RESPOSTA, t.answer())
                .set(IA_AUDITORIA_API.DS_FERRAMENTAS, t.tools())
                .set(IA_AUDITORIA_API.DS_ACOES, t.actions() == null ? null : JSONB.valueOf(t.actions()))
                .set(IA_AUDITORIA_API.CK_ERRO, t.error())
                .execute();
    }

    public List<AiDTO.AuditEntry> list() {
        return master.dsl()
                .selectFrom(IA_AUDITORIA_API)
                .orderBy(IA_AUDITORIA_API.PK_ID.desc())
                .limit(LIST_LIMIT)
                .fetch(r -> new AiDTO.AuditEntry(
                        r.get(IA_AUDITORIA_API.PK_ID),
                        r.get(IA_AUDITORIA_API.DT_QUANDO),
                        r.get(IA_AUDITORIA_API.DS_LOGIN),
                        r.get(IA_AUDITORIA_API.DS_TENANT),
                        r.get(IA_AUDITORIA_API.DS_TELA),
                        r.get(IA_AUDITORIA_API.DS_PERGUNTA),
                        r.get(IA_AUDITORIA_API.DS_RESPOSTA),
                        r.get(IA_AUDITORIA_API.DS_FERRAMENTAS),
                        r.get(IA_AUDITORIA_API.DS_ACOES) == null
                                ? null
                                : json.readTree(r.get(IA_AUDITORIA_API.DS_ACOES).data()),
                        r.get(IA_AUDITORIA_API.CK_ERRO)));
    }
}
