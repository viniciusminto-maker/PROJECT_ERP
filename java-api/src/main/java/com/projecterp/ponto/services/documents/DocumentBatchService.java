package com.projecterp.ponto.services.documents;

import com.projecterp.ponto.dao.documents.DocumentsDAO;
import com.projecterp.ponto.dao.documents.DocumentsDAO.SignatureRow;
import com.projecterp.ponto.dtos.documents.BatchFileDTO;
import com.projecterp.ponto.dtos.documents.BatchRequestDTO;
import com.projecterp.ponto.enums.DocumentValues;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.utils.Constants;
import com.projecterp.ponto.utils.DateUtils;
import com.projecterp.ponto.utils.TextUtils;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/*
 * ZIP of many copies: Company / Employee (badge) / document.pdf|html + indice.csv (one line per file). Only signed copies
 * unless includePending; a copy the caller does not reach is skipped. At most 1500 copies at once.
 */
@Service
@RequiredArgsConstructor
public class DocumentBatchService {
    /** at most this many copies in one ZIP */
    static final int MAX_FILES = 1500;

    private static final int ZIP_LEVEL = 6;
    private static final int NAME_MAX = 80;
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmm");
    private static final Pattern DATE_BR = Pattern.compile("(\\d{2})/(\\d{2})/(\\d{4})");
    private static final Pattern FORBIDDEN = Pattern.compile("[\\\\/:*?\"<>|]+");
    private static final Pattern SPACES = Pattern.compile("[" + DocumentRenderService.SPACE + "]+");
    private static final List<String> HEADER = List.of(
            "Empresa",
            "Colaborador",
            "Crachá",
            "Documento",
            "Período",
            "Situação",
            "Assinado em",
            "Semelhança facial",
            "Arquivo no ZIP");

    private final DocumentsDAO documents;
    private final DocumentRenderService render;

    @Transactional(readOnly = true)
    public BatchFileDTO batch(BatchRequestDTO in, CredentialsDTO who) {
        List<Integer> ids = chosenIds(in, who);
        if (ids.isEmpty()) throw new BusinessException("Nada para baixar com esse filtro.");
        if (ids.size() > MAX_FILES)
            throw new BusinessException("Muitos documentos de uma vez (máximo 1500): filtre mais (empresa, período…).");
        Map<String, byte[]> files = new LinkedHashMap<>();
        List<List<String>> rows = new ArrayList<>();
        rows.add(HEADER);
        int skipped = 0;
        for (Integer id : ids) {
            SignatureRow a = reachable(id, who);
            if (a == null || !a.signed() && !in.withPending()) {
                skipped++;
                continue;
            }
            String name = uniqueName(files.keySet(), a);
            files.put(name, render.signedFile(a).body());
            rows.add(indexRow(a, name));
        }
        if (files.isEmpty())
            throw new BusinessException(
                    in.withPending()
                            ? "Nada para baixar."
                            : "Nenhum documento ASSINADO na seleção (marque \"incluir pendentes\" para baixar os originais).");
        int count = files.size();
        files.put("indice.csv", csv(rows).getBytes(StandardCharsets.UTF_8));
        String stamp = LocalDateTime.now(Constants.ZONE).format(STAMP);
        return new BatchFileDTO("documentos_" + stamp + ".zip", zip(files), count, skipped);
    }

    /** the ids sent (without repetitions) or, without them, the ones the filter finds (one more than the limit) */
    private List<Integer> chosenIds(BatchRequestDTO in, CredentialsDTO who) {
        if (in.signatureIds() != null) {
            Set<Integer> s = new LinkedHashSet<>();
            for (Integer id : in.signatureIds()) if (id != null && id != 0) s.add(id);
            return new ArrayList<>(s);
        }
        return documents.searchIds(DocumentsService.searchFilter(in.filter()), who.companyIds(), MAX_FILES + 1);
    }

    private SignatureRow reachable(int id, CredentialsDTO who) {
        SignatureRow a = documents.signature(id);
        return a == null || !who.canReachCompany(a.companyId()) ? null : a;
    }

    /** Company/Employee (badge)/title[ period][ - PENDENTE].ext, numbered when repeated */
    private static String uniqueName(Set<String> used, SignatureRow a) {
        String folder = cleaned(a.companyName()) + "/" + cleaned(a.name()) + " (" + a.badge() + ")";
        String period = a.periodStart() != null ? " " + a.periodStart() + " a " + a.periodEnd() : "";
        String title = a.title() == null ? "" : a.title();
        String ext = DocumentValues.TYPE_PDF.equals(a.type()) ? ".pdf" : ".html";
        String base = folder + "/" + cleaned(a.title())
                + (!period.isEmpty() && !title.contains(DateUtils.br(a.periodStart())) ? period : "")
                + (a.signed() ? "" : " - PENDENTE");
        String name = base + ext;
        int k = 2;
        while (used.contains(name)) name = base + " (" + (k++) + ")" + ext;
        return name;
    }

    private static List<String> indexRow(SignatureRow a, String fileName) {
        List<String> l = new ArrayList<>();
        l.add(a.companyName());
        l.add(a.name());
        l.add(a.badge() == null ? null : String.valueOf(a.badge()));
        l.add(a.title());
        l.add(a.periodStart() != null ? brPeriod(a.periodStart(), a.periodEnd()) : "");
        l.add(a.signed() ? "Assinado" : "Pendente");
        l.add(a.signed() ? DocumentRenderService.brDateTime(a.signedAt()) : "");
        l.add(a.similarity() != null ? Math.round(a.similarity()) + "%" : "");
        l.add(fileName);
        return l;
    }

    private static String brPeriod(LocalDate start, LocalDate end) {
        return DateUtils.br(start) + " a " + DateUtils.br(end);
    }

    /** a name safe for a ZIP folder or file: dates with "-", no \ / : * ? " < > |, single spaces, up to 80 */
    static String cleaned(String s) {
        String t = s == null || s.isEmpty() ? "sem nome" : s;
        t = DATE_BR.matcher(t).replaceAll("$1-$2-$3");
        t = FORBIDDEN.matcher(t).replaceAll(" ");
        t = SPACES.matcher(t).replaceAll(" ");
        t = DocumentRenderService.trim(t);
        return t.length() > NAME_MAX ? t.substring(0, NAME_MAX) : t;
    }

    /** CSV with ";" (Excel pt-BR) and the UTF-8 BOM */
    static String csv(List<List<String>> rows) {
        StringBuilder b = new StringBuilder("﻿");
        for (int r = 0; r < rows.size(); r++) {
            if (r > 0) b.append("\r\n");
            List<String> row = rows.get(r);
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) b.append(';');
                b.append(TextUtils.csvField(row.get(i)));
            }
        }
        return b.toString();
    }

    /** the files in order, each folder as its own entry before the files ("a/", "a/b/") */
    static byte[] zip(Map<String, byte[]> files) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        Set<String> folders = new HashSet<>();
        for (Map.Entry<String, byte[]> f : files.entrySet()) {
            String n = f.getKey();
            List<String> parents = new ArrayList<>();
            for (int i = n.lastIndexOf('/', n.length() - 2); i > 0; i = n.lastIndexOf('/', i - 1))
                parents.addFirst(n.substring(0, i + 1));
            for (String p : parents) if (folders.add(p)) entries.put(p, null);
            entries.put(n, f.getValue());
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream z = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            z.setLevel(ZIP_LEVEL);
            for (Map.Entry<String, byte[]> e : entries.entrySet()) writeEntry(z, e.getKey(), e.getValue());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    private static void writeEntry(ZipOutputStream z, String name, byte[] body) throws IOException {
        ZipEntry e = new ZipEntry(name);
        if (body == null) { // folder
            e.setMethod(ZipEntry.STORED);
            e.setSize(0);
            e.setCompressedSize(0);
            e.setCrc(new CRC32().getValue());
            z.putNextEntry(e);
        } else {
            e.setMethod(ZipEntry.DEFLATED);
            z.putNextEntry(e);
            z.write(body);
        }
        z.closeEntry();
    }
}
