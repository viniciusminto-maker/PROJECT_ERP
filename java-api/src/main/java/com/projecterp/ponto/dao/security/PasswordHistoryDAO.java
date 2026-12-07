package com.projecterp.ponto.dao.security;

import static com.projecterp.ponto.jooq.entities.master.Tables.SENHAS_HIST_API;
import static org.jooq.impl.DSL.select;

import com.projecterp.ponto.db.MasterDsl;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/** Previous password hashes of each panel user (senhas_hist_api, master), so a recent password is not used again. */
@Repository
@RequiredArgsConstructor
public class PasswordHistoryDAO {
    private final MasterDsl master;

    public List<String> lastHashes(int userId, int limit) {
        return master.dsl()
                .select(SENHAS_HIST_API.DS_HASH)
                .from(SENHAS_HIST_API)
                .where(SENHAS_HIST_API.FK_ID_USUARIO.eq(userId))
                .orderBy(SENHAS_HIST_API.PK_ID.desc())
                .limit(limit)
                .fetch(SENHAS_HIST_API.DS_HASH);
    }

    public void insert(int userId, String previousHash) {
        master.dsl()
                .insertInto(SENHAS_HIST_API)
                .set(SENHAS_HIST_API.FK_ID_USUARIO, userId)
                .set(SENHAS_HIST_API.DS_HASH, previousHash)
                .execute();
    }

    /** keeps only the newest {@code limit} hashes of the user */
    public void keepLast(int userId, int limit) {
        var h = SENHAS_HIST_API;
        master.dsl()
                .deleteFrom(h)
                .where(h.FK_ID_USUARIO.eq(userId))
                .and(h.PK_ID.notIn(select(h.PK_ID)
                        .from(h)
                        .where(h.FK_ID_USUARIO.eq(userId))
                        .orderBy(h.PK_ID.desc())
                        .limit(limit)))
                .execute();
    }
}
