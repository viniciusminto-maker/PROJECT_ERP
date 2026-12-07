package com.projecterp.ponto.services.ppe;

import com.projecterp.ponto.dao.ppe.CaepiDAO;
import com.projecterp.ponto.dao.ppe.CaepiDAO.CaRow;
import com.projecterp.ponto.dtos.ppe.CaDTO;
import com.projecterp.ponto.dtos.ppe.CaLookupDTO;
import com.projecterp.ponto.dtos.ppe.CaRegistryStatusDTO;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.model.PpeRules;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLConnection;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * The official CA registry (CAEPI / MTE): lookups for the screens and the download of the public file (a ZIP with one
 * pipe-separated .txt) that replaces the whole table in the master database, all or nothing. The download is Java only
 * (java.net.http.HttpClient for http/https; the public file is on the government FTP, which HttpClient does not speak,
 * so an ftp:// address uses the JDK URL connection). Started by cron/CaepiJob (empty at startup, daily at 03:15).
 */
@Service
@Slf4j
public class CaepiService {
    static final String CAEPI_URL =
            "ftp://ftp.mtps.gov.br/portal/fiscalizacao/seguranca-e-saude-no-trabalho/caepi/tgg_export_caepi.zip";

    /** ConsultaCA page of a CA (shown by the screen) */
    static final String CONSULTA_CA_URL = "https://consultaca.com/";

    /** a download with fewer CAs than this is incomplete and keeps the current registry */
    static final int MIN_CAS = 1000;

    static final Duration DOWNLOAD_TIMEOUT = Duration.ofSeconds(300);

    /** columns of a line of the CAEPI file */
    static final int MIN_COLUMNS = 19;

    /** distinct CAs per batch of the legacy import (it decides which line of a repeated CA is kept, see parse) */
    static final int LEGACY_BATCH = 3000;

    private final CaepiDAO caepi;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public CaepiService(CaepiDAO caepi) {
        this.caepi = caepi;
    }

    /* ======================================================================= lookups */

    /** a CA of the official registry and its ConsultaCA page; 404 when it is not there */
    public CaLookupDTO lookup(String number) {
        CaDTO ca = find(number);
        if (ca == null)
            throw new NotFoundException("CA não encontrado na base oficial do Ministério do Trabalho. Confira o número"
                    + " (ou atualize a base de CA).");
        return new CaLookupDTO(ca, CONSULTA_CA_URL + ca.number());
    }

    /** the CA of the official registry (null when the number is empty or not there) */
    public CaDTO find(String number) {
        String ca = PpeRules.caNumber(number);
        if (ca == null) return null;
        CaRow r = caepi.find(ca);
        return r == null ? null : dto(r);
    }

    static CaDTO dto(CaRow r) {
        return new CaDTO(
                r.ca(),
                r.validUntil() == null ? null : r.validUntil().toString(),
                r.status(),
                r.manufacturer(),
                r.equipment(),
                r.description(),
                r.brand(),
                r.reference(),
                r.color(),
                r.approvedFor(),
                r.standard(),
                r.nature());
    }

    /** validity and status of the CAs in the registry; empty when the master is unreachable (the material's data wins) */
    public Map<String, CaepiDAO.Validity> validity(Collection<String> cas) {
        try {
            return caepi.validity(cas);
        } catch (RuntimeException e) {
            log.warn("[ppe] CA registry unreachable: {}", ExUtils.formatEx(e));
            return Map.of();
        }
    }

    public CaRegistryStatusDTO status() {
        CaepiDAO.Status s = caepi.status();
        return new CaRegistryStatusDTO(s.count(), s.updatedAt(), running.get());
    }

    /** the status, or null when the master is unreachable (the screens still open) */
    public CaRegistryStatusDTO statusOrNull() {
        try {
            return status();
        } catch (RuntimeException e) {
            log.warn("[ppe] CA registry status: {}", ExUtils.formatEx(e));
            return null;
        }
    }

    /* ======================================================================= download */

    /** at startup: downloads only when the registry is still empty (new server) */
    public void refreshIfEmpty() {
        try {
            if (caepi.status().count() == 0) refreshInBackground();
        } catch (RuntimeException e) {
            log.warn("[ppe] CA registry: {}", ExUtils.formatEx(e));
        }
    }

    /** starts a download unless one is running */
    public void refreshInBackground() {
        if (!running.compareAndSet(false, true)) return;
        Thread.startVirtualThread(() -> {
            try {
                log.info("[ppe] CA registry updated: {} CAs", refresh());
            } catch (Exception e) {
                if (e instanceof InterruptedException) Thread.currentThread().interrupt();
                log.warn("[ppe] CA registry: {}", ExUtils.formatEx(e));
            } finally {
                running.set(false);
            }
        });
    }

    /** downloads, reads and replaces the registry; returns how many CAs */
    int refresh() throws IOException, InterruptedException {
        List<CaRow> rows = parse(textOf(download(URI.create(CAEPI_URL))));
        if (rows.size() < MIN_CAS)
            throw new IllegalStateException(
                    "CAEPI download incomplete (" + rows.size() + " CAs): the current registry was kept");
        caepi.replaceAll(rows);
        return rows.size();
    }

    byte[] download(URI uri) throws IOException, InterruptedException {
        if ("ftp".equalsIgnoreCase(uri.getScheme())) {
            URLConnection c = uri.toURL().openConnection();
            c.setConnectTimeout((int) Constants.HTTP_CONNECT_TIMEOUT.toMillis());
            c.setReadTimeout((int) DOWNLOAD_TIMEOUT.toMillis());
            try (InputStream in = c.getInputStream()) {
                return in.readAllBytes();
            }
        }
        try (HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Constants.HTTP_CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build()) {
            HttpResponse<byte[]> r = http.send(
                    HttpRequest.newBuilder(uri).timeout(DOWNLOAD_TIMEOUT).GET().build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (r.statusCode() < 200 || r.statusCode() > 299)
                throw new IOException("CAEPI download answered HTTP " + r.statusCode());
            return r.body();
        }
    }

    /** the .txt inside the ZIP, decoded as UTF-8 */
    static String textOf(byte[] zip) throws IOException {
        try (ZipInputStream z = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; )
                if (!e.isDirectory() && e.getName().toLowerCase(Locale.ROOT).endsWith(".txt"))
                    return new String(z.readAllBytes(), StandardCharsets.UTF_8);
        }
        throw new IOException("CAEPI file without the expected .txt");
    }

    /**
     * The lines of the file (first one is the header): fields separated by "|"; a description with a line break comes
     * in two lines (fewer than 19 fields) and is joined with the next. The same CA again keeps its first position, as
     * the legacy import wrote it: it read the file in batches of LEGACY_BATCH distinct CAs; inside a batch the last
     * line of a CA wins, and a CA already written by an earlier batch only takes the validity and status of the later
     * line (ON CONFLICT ... SET validade, situacao).
     */
    static List<CaRow> parse(String text) {
        Map<String, CaRow> written = new LinkedHashMap<>();
        Map<String, CaRow> batch = new LinkedHashMap<>();
        String pending = "";
        boolean header = true;
        for (String line : text.split("\r\n|\n|\r", -1)) {
            if (header) {
                header = false;
                continue;
            }
            String row = pending.isEmpty() ? line : pending + " " + line;
            String[] f = row.split("\\|", -1);
            if (f.length < MIN_COLUMNS) {
                pending = row;
                continue;
            }
            pending = "";
            String ca = PpeRules.caNumber(f[0]);
            if (ca == null) continue;
            batch.put(ca, row(ca, f));
            if (batch.size() >= LEGACY_BATCH) flush(batch, written);
        }
        flush(batch, written);
        return new ArrayList<>(written.values());
    }

    /** a legacy batch reaching the table: a new CA whole, a CA already there only with the validity and status */
    private static void flush(Map<String, CaRow> batch, Map<String, CaRow> written) {
        for (CaRow r : batch.values()) {
            CaRow before = written.get(r.ca());
            written.put(
                    r.ca(),
                    before == null
                            ? r
                            : new CaRow(
                                    before.ca(),
                                    r.validUntil(),
                                    r.status(),
                                    before.cnpj(),
                                    before.manufacturer(),
                                    before.nature(),
                                    before.equipment(),
                                    before.description(),
                                    before.brand(),
                                    before.reference(),
                                    before.color(),
                                    before.approvedFor(),
                                    before.standard()));
        }
        batch.clear();
    }

    private static CaRow row(String ca, String[] f) {
        return new CaRow(
                ca,
                DateUtils.parseBrOrNull(TextUtils.truncate(f[1], 10)),
                PpeRules.clip(f[2], 30),
                PpeRules.clip(f[4], 20),
                PpeRules.clip(f[5], 200),
                PpeRules.clip(f[6], 30),
                PpeRules.clip(f[7], 200),
                PpeRules.clip(f[8], 3000),
                PpeRules.clip(f[9], 300),
                PpeRules.clip(f[10], 300),
                PpeRules.clip(f[11], 120),
                PpeRules.clip(f[12], 1000),
                PpeRules.clip(f[18], 300));
    }
}
