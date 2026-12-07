package com.projecterp.ponto.dao.auth;

import static com.projecterp.ponto.jooq.entities.master.Tables.LOGIN_ATTEMPTS_API;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.when;

import com.projecterp.ponto.db.MasterDsl;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Login lock per key in the master (login_attempts_api), so it holds across API instances. */
@Repository
@RequiredArgsConstructor
public class LoginAttemptsDAO {
    private final MasterDsl master;

    /** key -> {failures, locked until} of the keys that are still locked at "now" */
    @Transactional(transactionManager = "masterTransactionManager", readOnly = true)
    public Map<String, Lock> activeLocks(Collection<String> keys, OffsetDateTime now) {
        return master.dsl()
                .select(LOGIN_ATTEMPTS_API.ATTEMPT_KEY, LOGIN_ATTEMPTS_API.FAILURES, LOGIN_ATTEMPTS_API.LOCKED_UNTIL)
                .from(LOGIN_ATTEMPTS_API)
                .where(LOGIN_ATTEMPTS_API.ATTEMPT_KEY.in(keys))
                .and(LOGIN_ATTEMPTS_API.LOCKED_UNTIL.gt(now))
                .fetchMap(
                        LOGIN_ATTEMPTS_API.ATTEMPT_KEY,
                        r -> new Lock(r.get(LOGIN_ATTEMPTS_API.FAILURES), r.get(LOGIN_ATTEMPTS_API.LOCKED_UNTIL)));
    }

    /** one more failure: counts on while the key is locked, starts again at 1 after the lock ran out */
    @Transactional(transactionManager = "masterTransactionManager")
    public void registerFailure(String key, OffsetDateTime now, OffsetDateTime lockedUntil) {
        master.dsl()
                .insertInto(LOGIN_ATTEMPTS_API)
                .set(LOGIN_ATTEMPTS_API.ATTEMPT_KEY, key)
                .set(LOGIN_ATTEMPTS_API.FAILURES, 1)
                .set(LOGIN_ATTEMPTS_API.LOCKED_UNTIL, lockedUntil)
                .onConflict(LOGIN_ATTEMPTS_API.ATTEMPT_KEY)
                .doUpdate()
                .set(
                        LOGIN_ATTEMPTS_API.FAILURES,
                        when(LOGIN_ATTEMPTS_API.LOCKED_UNTIL.gt(now), LOGIN_ATTEMPTS_API.FAILURES.plus(1))
                                .otherwise(1))
                .set(LOGIN_ATTEMPTS_API.LOCKED_UNTIL, excluded(LOGIN_ATTEMPTS_API.LOCKED_UNTIL))
                .execute();
    }

    @Transactional(transactionManager = "masterTransactionManager")
    public void clear(String key) {
        master.dsl()
                .deleteFrom(LOGIN_ATTEMPTS_API)
                .where(LOGIN_ATTEMPTS_API.ATTEMPT_KEY.eq(key))
                .execute();
    }

    /** removes the keys whose lock already ran out (hourly cleanup) */
    @Transactional(transactionManager = "masterTransactionManager")
    public int deleteExpired(OffsetDateTime now) {
        return master.dsl()
                .deleteFrom(LOGIN_ATTEMPTS_API)
                .where(LOGIN_ATTEMPTS_API.LOCKED_UNTIL.lt(now))
                .execute();
    }

    public record Lock(int failures, OffsetDateTime lockedUntil) {}
}
