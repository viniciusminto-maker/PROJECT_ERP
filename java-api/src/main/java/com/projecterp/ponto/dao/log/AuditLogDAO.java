package com.projecterp.ponto.dao.log;

import com.projecterp.ponto.db.Audit;
import java.util.function.Supplier;

/* Autor e IP de quem fez o pedido, gravados junto com cada linha do log de operações (hs_tb_01981) durante o pedido. */
public final class AuditLogDAO {
    private AuditLogDAO() {}

    /** {login, ip} de quem fez o pedido; herdado pelas threads que o pedido inicia (jobs) */
    public static void enter(Supplier<String[]> actor) {
        Audit.enter(actor);
    }

    public static void exit() {
        Audit.exit();
    }
}
