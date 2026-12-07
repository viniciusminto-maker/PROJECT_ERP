package com.projecterp.ponto.services.fiscal;

import static com.projecterp.ponto.model.AfdLayout.crc16;
import static com.projecterp.ponto.model.AfdLayout.dh;
import static com.projecterp.ponto.model.AfdLayout.digits;
import static com.projecterp.ponto.model.AfdLayout.doc;
import static com.projecterp.ponto.model.AfdLayout.num;
import static com.projecterp.ponto.model.AfdLayout.pad;
import static com.projecterp.ponto.model.AfdLayout.text;

import com.projecterp.ponto.dao.fiscal.ArpDAO;
import com.projecterp.ponto.dao.fiscal.ArpDAO.ArpRecord;
import com.projecterp.ponto.dao.fiscal.ArpDAO.CompanyRow;
import com.projecterp.ponto.dao.fiscal.ArpDAO.ConfigRow;
import com.projecterp.ponto.dao.fiscal.ArpDAO.LegacyPunchRow;
import com.projecterp.ponto.dao.fiscal.ArpDAO.PersonCompanyRow;
import com.projecterp.ponto.dao.fiscal.ArpDAO.RecordRow;
import com.projecterp.ponto.model.AfdLayout;
import com.projecterp.ponto.utils.Constants;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/*
 * ARP of the REP-P (Portaria MTP 671/2021, Annex IX + AFD layout 004):
 *  - NSR: ONE sequence per ESTABLISHMENT (CNPJ/CPF), shared by every collector and record type (2, 5, 7);
 *  - each record is written ONCE with the final AFD line (CRC-16/KERMIT on types 2 and 5; chained SHA-256 on type 7);
 *  - the old WEB/APK punches migrate once into the establishment series, while it has no new punch;
 *  - the AFD of the REP-P is the whole ARP of the establishment, exactly as written, with header and trailer.
 * Called inside the punch transaction (the caller holds the series lock); no HTTP here.
 */
@Service
@RequiredArgsConstructor
public class ArpRecordService {
    public static final short EMPLOYER = 2;
    public static final short EMPLOYEE = 5;
    public static final short PUNCH = 7;

    /** collector code of the app (01) and of the web (02); anything else is 05 */
    public static final String APP_COLLECTOR = "01";

    public static final String WEB_COLLECTOR = "02";

    private static final String OTHER_COLLECTOR = "05";
    private static final Pattern COLLECTOR = Pattern.compile("^0[1-5]$");

    private final ArpDAO arp;

    /** an establishment: company id, name, document type (1 CNPJ, 2 CPF), document, CNO and its series */
    public record Establishment(Integer id, String name, String type, String doc, String cno, String serial) {}

    /** a punch to write: establishment, CPF, name, punch time, collector, offline, recording time, origin */
    public record PunchInput(
            Establishment establishment,
            String cpf,
            String name,
            LocalDateTime punchTime,
            String collector,
            boolean offline,
            LocalDateTime recordedAt,
            String origin,
            boolean migrating) {}

    /** the written punch: series, NSR (9 digits), hash, recording time */
    public record ArpPunch(String serial, String nsr, String hash, LocalDateTime recordedAt) {}

    /** migration of the old punches of one establishment */
    public record SerialMigration(String serial, int migrated, Integer withoutCpf, String reason) {}

    /** migration of every establishment and the old punches still outside the ARP */
    public record Migration(List<SerialMigration> establishments, int outsideAfd) {}

    /** the AFD of the REP-P of an establishment */
    public record AfdFile(
            String fileName,
            String content,
            List<String> warnings,
            int records,
            int punches,
            Long firstNsr,
            Long lastNsr) {}

    /** a clock found in an imported AFD (Routines -> AFD import): series, REP-C | REP-1510, CNPJ, company */
    public void registerClock(String serial, String type, String cnpj, String companyName) {
        String c = digits(cnpj);
        String n = text(companyName);
        arp.upsertClock(
                serial, type, c.length() > 14 ? c.substring(0, 14) : c, n.length() > 150 ? n.substring(0, 150) : n);
    }

    public Map<String, String> clockTypes() {
        return arp.clockTypes();
    }

    /** the REP-P configuration (empty fields when never saved) */
    public ConfigRow config() {
        ConfigRow c = arp.config();
        return c == null ? new ConfigRow(null, null, null) : c;
    }

    /** the establishment of the employee (his company), or null when the company has no CNPJ/CPF */
    public Establishment establishmentOf(int employeeId) {
        CompanyRow e = arp.companyOfEmployee(employeeId);
        return e == null ? null : establishment(e);
    }

    /** the establishment of a company row, or null without a document */
    public static Establishment establishment(CompanyRow e) {
        String serial = AfdLayout.companySerial(e.cnpj(), e.cpf());
        if (serial == null) return null;
        String d = serial.substring(2);
        return new Establishment(
                e.id(), text(e.name()).trim(), d.length() == 14 ? "1" : "2", d, digits(e.cno()), serial);
    }

    /* ------------------------------------------------------------------ punch of the REP-P */

    /**
     * Writes the punch in the ARP (and before it, when needed, the type 2 of the employer and the type 5 of the employee).
     * Call INSIDE the punch transaction, with the series lock.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public ArpPunch registerPunch(PunchInput in) {
        Establishment est = in.establishment();
        if (!in.migrating() && !arp.hasRecords(est.serial())) migrateSerial(est, null);
        ConfigRow cfg = config();
        LocalDateTime recordedAt = in.recordedAt() != null ? in.recordedAt() : arp.now();
        String responsible = digits(cfg.responsibleCpf());
        writeEmployerIfChanged(est, cfg, responsible, recordedAt);
        String cpf12 = num(in.cpf(), 12);
        writeEmployeeIfChanged(est, cpf12, in.name(), responsible, recordedAt);
        return writePunch(est, cpf12, in, recordedAt);
    }

    /** type 2: employer (first time or changed data) */
    private void writeEmployerIfChanged(
            Establishment est, ConfigRow cfg, String responsible, LocalDateTime recordedAt) {
        String location = text(cfg.location());
        String key = String.join("|", est.type(), est.doc(), est.cno(), est.name(), location);
        String last = arp.lastKey(est.serial(), EMPLOYER, null);
        if (key.equals(last)) return;
        long nsr = arp.nextNsr(est.serial());
        String b = num(nsr, 9) + "2" + dh(recordedAt) + num(responsible, 14) + est.type() + doc(est.doc(), 14)
                + (est.cno().isEmpty() ? pad("", 14) : num(est.cno(), 14)) + pad(est.name(), 150) + pad(location, 100);
        arp.insertRecord(new ArpRecord(
                est.serial(), nsr, EMPLOYER, recordedAt, null, b + crc16(b), null, key, null, null, recordedAt, null));
    }

    /** type 5: employee (inclusion on the first punch, change when the name changed) */
    private void writeEmployeeIfChanged(
            Establishment est, String cpf12, String name, String responsible, LocalDateTime recordedAt) {
        String upper = text(name).trim().toUpperCase(Locale.ROOT);
        boolean known = arp.hasType(est.serial(), EMPLOYEE, cpf12);
        String last = known ? arp.lastKey(est.serial(), EMPLOYEE, cpf12) : null;
        if (known && upper.equals(last)) return;
        long nsr = arp.nextNsr(est.serial());
        String b = num(nsr, 9) + "5" + dh(recordedAt) + (known ? "A" : "I") + cpf12 + pad(upper, 52) + pad("", 4)
                + num(responsible, 11);
        arp.insertRecord(new ArpRecord(
                est.serial(),
                nsr,
                EMPLOYEE,
                recordedAt,
                cpf12,
                b + crc16(b),
                null,
                upper,
                null,
                null,
                recordedAt,
                null));
    }

    /** type 7: the punch, SHA-256 chained with the previous type 7 of the establishment */
    private ArpPunch writePunch(Establishment est, String cpf12, PunchInput in, LocalDateTime recordedAt) {
        long nsr = arp.nextNsr(est.serial());
        String previous = arp.lastPunchHash(est.serial());
        String collector =
                in.collector() != null && COLLECTOR.matcher(in.collector()).find() ? in.collector() : OTHER_COLLECTOR;
        String b = num(nsr, 9) + "7" + dh(in.punchTime()) + cpf12 + dh(recordedAt) + collector
                + (in.offline() ? "1" : "0");
        String hash = AfdLayout.sha256Latin1(b + text(previous));
        arp.insertRecord(new ArpRecord(
                est.serial(),
                nsr,
                PUNCH,
                in.punchTime(),
                cpf12,
                b + hash,
                hash,
                null,
                collector,
                in.offline(),
                recordedAt,
                in.origin()));
        return new ArpPunch(est.serial(), AfdLayout.leftZeros(Long.toString(nsr), 9), hash, recordedAt);
    }

    /* ------------------------------------------------------------------ old WEB/APK punches */

    /** an old punch with the establishment series that owns it */
    record LegacyPunch(LegacyPunchRow row, String establishmentSerial, String name, String cpf) {}

    /** the old punches identified by the employee that received them or by the CPF, in recording order */
    List<LegacyPunch> loadLegacy() {
        List<LegacyPunchRow> punches = arp.legacyPunches();
        if (punches.isEmpty()) return new ArrayList<>();
        Map<String, Integer> owner = new LinkedHashMap<>();
        for (ArpDAO.LegacyLinkRow x : arp.legacyLinks()) owner.putIfAbsent(x.serial() + ":" + x.nsr(), x.employeeId());
        List<PersonCompanyRow> people = arp.peopleWithCompany();
        Map<Integer, PersonCompanyRow> byId = new HashMap<>();
        Map<String, PersonCompanyRow> byCpf = new HashMap<>();
        for (PersonCompanyRow p : people) {
            byId.put(p.employeeId(), p);
            if (!p.cpf().isEmpty()) byCpf.putIfAbsent(p.cpf(), p);
        }
        List<LegacyPunch> out = new ArrayList<>();
        for (LegacyPunchRow m : punches) {
            Integer id = owner.get(m.serial() + ":" + m.nsr());
            PersonCompanyRow p = id != null && id != 0 ? byId.get(id) : null;
            if (p == null && !m.cpf().isEmpty()) p = byCpf.get(m.cpf());
            if (p == null) continue;
            String serial = AfdLayout.companySerial(p.companyCnpj(), p.companyCpf());
            if (serial == null) continue;
            out.add(new LegacyPunch(m, serial, p.name(), m.cpf().isEmpty() ? p.cpf() : m.cpf()));
        }
        out.sort(Comparator.comparing(
                        (LegacyPunch a) -> a.row().recordedAt(), Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(a -> a.row().punchTime(), Comparator.nullsFirst(Comparator.naturalOrder()))
                .thenComparing(a -> text(a.row().serial()))
                .thenComparingLong(a -> parseLong(a.row().nsr())));
        return out;
    }

    /** migrates ONCE, only while the establishment has no new punch */
    @Transactional
    public SerialMigration migrateSerial(Establishment est, List<LegacyPunch> legacy) {
        if (arp.newPunchCount(est.serial()) != 0)
            return new SerialMigration(est.serial(), 0, null, "o estabelecimento já tem batidas novas");
        int migrated = 0, withoutCpf = 0;
        for (LegacyPunch m : legacy != null ? legacy : loadLegacy()) {
            if (!est.serial().equals(m.establishmentSerial())) continue;
            String origin =
                    ArpDAO.LEGACY_ORIGIN + m.row().serial() + ":" + m.row().nsr();
            if (arp.originExists(origin)) continue;
            String cpf = digits(m.cpf());
            if (cpf.length() < 11) {
                withoutCpf++;
                continue;
            }
            boolean app = "APK".equals(m.row().serial());
            boolean offline = app
                    && Duration.between(m.row().punchTime(), m.row().recordedAt())
                                    .toMillis()
                            > Constants.OFFLINE_LIMIT_MS;
            registerPunch(new PunchInput(
                    est,
                    cpf.length() > 12 ? cpf.substring(0, 12) : cpf,
                    m.name(),
                    m.row().punchTime(),
                    app ? APP_COLLECTOR : WEB_COLLECTOR,
                    offline,
                    m.row().recordedAt(),
                    origin,
                    true));
            migrated++;
        }
        return new SerialMigration(est.serial(), migrated, withoutCpf, null);
    }

    /** every company of the tenant (FiscalArpMigrationJob, never a screen) */
    @Transactional
    public Migration migrateAll() {
        List<LegacyPunch> legacy = loadLegacy();
        List<SerialMigration> out = new ArrayList<>();
        for (CompanyRow e : arp.companies()) {
            Establishment est = establishment(e);
            if (est != null) out.add(migrateSerial(est, legacy));
        }
        return new Migration(out, arp.legacyOutsideCount());
    }

    /* ------------------------------------------------------------------ AFD of the REP-P */

    /** the whole ARP of the establishment, exactly as written, with header and trailer */
    public AfdFile afd(Establishment est, LocalDateTime now) {
        if (!arp.hasRecords(est.serial())) migrateSerial(est, null);
        ConfigRow cfg = config();
        List<RecordRow> regs = arp.records(est.serial());
        String inpi = digits(cfg.inpi());
        List<String> rows = new ArrayList<>();
        String head = afdHeader(est, regs, inpi, now);
        rows.add(head + crc16(head));
        for (RecordRow r : regs) rows.add(text(r.line()));
        rows.add(trailer(regs.stream().map(RecordRow::type).toList()));
        rows.add(pad(AfdLayout.SIGNATURE_LINE, 100));
        return new AfdFile(
                "AFD" + (inpi.isEmpty() ? "0" : inpi) + est.doc() + "REP_P.txt",
                String.join("\r\n", rows) + "\r\n",
                afdWarnings(regs, inpi, cfg),
                regs.size(),
                (int) regs.stream().filter(r -> r.type() == PUNCH).count(),
                regs.isEmpty() ? null : regs.get(0).nsr(),
                regs.isEmpty() ? null : regs.get(regs.size() - 1).nsr());
    }

    private static String afdHeader(Establishment est, List<RecordRow> regs, String inpi, LocalDateTime now) {
        LocalDate first = regs.stream()
                .map(r -> r.reference().toLocalDate())
                .min(Comparator.naturalOrder())
                .orElse(now.toLocalDate());
        LocalDate last = regs.stream()
                .map(r -> r.reference().toLocalDate())
                .max(Comparator.naturalOrder())
                .orElse(now.toLocalDate());
        return "000000000" + "1" + est.type() + pad(est.doc(), 14)
                + (est.cno().isEmpty() ? pad("", 14) : num(est.cno(), 14))
                + pad(est.name(), 150) + pad(inpi, 17) + first + last + dh(now) + AfdLayout.LAYOUT
                + AfdLayout.DEVELOPER_TYPE + pad(AfdLayout.DEVELOPER_DOC, 14) + pad("", 30);
    }

    private static List<String> afdWarnings(List<RecordRow> regs, String inpi, ConfigRow cfg) {
        List<String> warnings = new ArrayList<>();
        for (int i = 1; i < regs.size(); i++)
            if (regs.get(i).nsr() != regs.get(i - 1).nsr() + 1) {
                warnings.add("Lacuna de NSR entre " + regs.get(i - 1).nsr() + " e "
                        + regs.get(i).nsr() + ".");
                break;
            }
        if (inpi.isEmpty())
            warnings.add("Número de registro do REP-P no INPI não configurado: o cabeçalho e o nome do arquivo saíram"
                    + " com zeros. Configure na tela do AFD.");
        if (digits(cfg.responsibleCpf()).isEmpty())
            warnings.add("CPF do responsável não configurado: os registros 2 e 5 gravados até agora saíram com zeros"
                    + " nesse campo (a partir da configuração, os novos saem com o CPF).");
        if (regs.isEmpty()) warnings.add("Nenhum registro do REP-P deste estabelecimento.");
        if (!regs.isEmpty() && regs.get(0).nsr() != 1) warnings.add("A sequência não começa no NSR 1.");
        return warnings;
    }

    /** trailer 999999999 with the count of each record type 2..7 */
    public static String trailer(List<? extends Number> types) {
        StringBuilder t = new StringBuilder("999999999");
        for (int type = 2; type <= 7; type++) {
            final int k = type;
            t.append(AfdLayout.leftZeros(
                    String.valueOf(types.stream().filter(x -> x.intValue() == k).count()), 9));
        }
        return t.append('9').toString();
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(digits(s));
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
