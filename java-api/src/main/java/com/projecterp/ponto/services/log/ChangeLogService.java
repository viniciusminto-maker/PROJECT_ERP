package com.projecterp.ponto.services.log;

import com.projecterp.ponto.dao.log.ChangeLogDAO;
import com.projecterp.ponto.dtos.log.LogDTO;
import com.projecterp.ponto.exceptions.ForbiddenException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.TextUtils;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/*
 * Settings -> change log (log_api) and system log (hs_tb_01981): pages of 100 with the filters and the CSV export
 * (";" separated, UTF-8 with BOM, up to 50,000 rows). The log is of the whole tenant: only a user without company
 * restriction reads it.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChangeLogService {
    private static final String BOM = "﻿";
    private static final String CHANGES_HEADER =
            "quando;usuario;ip;modulo;acao;colaborador;cracha;rota;o que mudou / dados\r\n";
    private static final String SYSTEM_HEADER = "id;quando;tipo;tabela;observação;login;ip;usuário\r\n";

    private final ChangeLogDAO changeLogDAO;
    private final JsonMapper json;

    public LogDTO.ChangePage changes(LogDTO.ChangeFilter filter, int page, CredentialsDTO who) {
        checkWholeTenant(who);
        int p = Math.max(1, page);
        return new LogDTO.ChangePage(
                changeLogDAO.changeCount(filter),
                p,
                changeLogDAO.changes(filter, ChangeLogDAO.PAGE_SIZE, (p - 1) * ChangeLogDAO.PAGE_SIZE),
                changeLogDAO.modules(),
                changeLogDAO.users());
    }

    public LogDTO.CsvFile changesCsv(LogDTO.ChangeFilter filter, CredentialsDTO who) {
        checkWholeTenant(who);
        List<LogDTO.ChangeEntry> rows = changeLogDAO.changes(filter, ChangeLogDAO.CSV_LIMIT, 0);
        return csv(
                "log-" + who.tenant() + ".csv",
                CHANGES_HEADER,
                rows,
                r -> List.of(
                        text(r.at()),
                        text(r.user()),
                        text(r.ip()),
                        text(r.module()),
                        text(r.action()),
                        text(r.personName()),
                        text(r.badge()),
                        text(r.route()),
                        r.changes() != null
                                ? json.writeValueAsString(r.changes())
                                : r.data() != null ? r.data().toString() : ""));
    }

    public LogDTO.SystemPage system(LogDTO.SystemFilter filter, int page, CredentialsDTO who) {
        checkWholeTenant(who);
        int p = Math.max(1, page);
        return new LogDTO.SystemPage(
                changeLogDAO.systemCount(filter),
                p,
                changeLogDAO.system(filter, ChangeLogDAO.PAGE_SIZE, (p - 1) * ChangeLogDAO.PAGE_SIZE),
                changeLogDAO.systemTypes());
    }

    public LogDTO.CsvFile systemCsv(LogDTO.SystemFilter filter, CredentialsDTO who) {
        checkWholeTenant(who);
        List<LogDTO.SystemEntry> rows = changeLogDAO.system(filter, ChangeLogDAO.CSV_LIMIT, 0);
        return csv(
                "log-sistema-" + who.tenant() + ".csv",
                SYSTEM_HEADER,
                rows,
                r -> List.of(
                        text(r.id()),
                        text(r.at()),
                        text(r.type()),
                        text(r.table()),
                        text(r.observation()),
                        text(r.login()),
                        text(r.ip()),
                        text(r.user())));
    }

    /** the log is of the whole tenant: a user restricted to some companies does not read it */
    private static void checkWholeTenant(CredentialsDTO who) {
        if (who.companyIds() != null)
            throw new ForbiddenException(
                    "O log é da base inteira: só usuários sem restrição de empresa consultam.", "FORBIDDEN");
    }

    private static <T> LogDTO.CsvFile csv(
            String fileName, String header, List<T> rows, Function<T, List<String>> columns) {
        StringBuilder sb = new StringBuilder(BOM).append(header);
        for (T row : rows) {
            List<String> quoted =
                    columns.apply(row).stream().map(TextUtils::csvQuotedOneLine).toList();
            sb.append(String.join(";", quoted)).append("\r\n");
        }
        return new LogDTO.CsvFile(fileName, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static String text(Object v) {
        return v == null ? "" : String.valueOf(v);
    }
}
