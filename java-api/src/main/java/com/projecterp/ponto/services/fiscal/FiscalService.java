package com.projecterp.ponto.services.fiscal;

import static com.projecterp.ponto.model.AfdLayout.crc16;
import static com.projecterp.ponto.model.AfdLayout.dh;
import static com.projecterp.ponto.model.AfdLayout.digits;
import static com.projecterp.ponto.model.AfdLayout.num;
import static com.projecterp.ponto.model.AfdLayout.pad;
import static com.projecterp.ponto.model.AfdLayout.text;

import com.projecterp.ponto.dao.fiscal.ArpDAO;
import com.projecterp.ponto.dao.fiscal.ArpDAO.CompanyRow;
import com.projecterp.ponto.dao.fiscal.FiscalDAO;
import com.projecterp.ponto.dao.fiscal.FiscalDAO.ArpSeriesRow;
import com.projecterp.ponto.dao.fiscal.FiscalDAO.ClockPunchRow;
import com.projecterp.ponto.dao.fiscal.FiscalDAO.PersonDocsRow;
import com.projecterp.ponto.dtos.fiscal.AejRequestDTO;
import com.projecterp.ponto.dtos.fiscal.AfdRequestDTO;
import com.projecterp.ponto.dtos.fiscal.CertificateDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalConfigDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalConfigSaveDTO;
import com.projecterp.ponto.dtos.fiscal.FiscalFileDTO;
import com.projecterp.ponto.dtos.fiscal.RepDTO;
import com.projecterp.ponto.dtos.fiscal.RepsDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.model.AfdLayout;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.fiscal.ArpRecordService.Establishment;
import com.projecterp.ponto.services.scope.CompanyScopeService;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/*
 * Fiscal files of the Portaria MTP 671/2021:
 *  - AEJ: the original routine (prc_aej_arquivo), with the employee filter and the 99 trailer recounted;
 *  - AFD of the REP-P: the ARP of the establishment exactly as written (ArpRecordService.afd);
 *  - physical clock (REP-C/1510) and the old WEB/APK series: rebuilt from the imported punches.
 * Every file goes with the detached CAdES signature (.p7s) of the same bytes the screen saves.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class FiscalService {
    static final String UNSIGNED_WARNING = "Arquivo SEM assinatura eletrônica: a Portaria 671 exige o .p7s (CAdES) com"
            + " certificado ICP-Brasil. Configure o certificado A1 no servidor (CERT_PFX) para os arquivos saírem"
            + " assinados.";

    private static final Pattern REPP_SERIAL = Pattern.compile("^RP\\d+$");
    private static final Pattern REPC_SERIAL = Pattern.compile("^\\d{17}$");
    private static final Pattern AEJ_PERSON_RECORD = Pattern.compile("^0[3567]\\|");
    private static final Pattern AEJ_NO_CPF = Pattern.compile("^03\\|\\d+\\|\\|");
    private static final List<String> AEJ_TYPES = List.of("01", "02", "03", "04", "05", "06", "07", "08");

    private final FiscalDAO fiscal;
    private final ArpDAO arpDao;
    private final ArpRecordService arp;
    private final SignatureService signature;
    private final CompanyScopeService scope;
    private final PlatformTransactionManager transactionManager;

    /** a company of the files: id, name, document type, document, CNO */
    record Company(Integer id, String name, String type, String doc, String cno) {}

    /* ------------------------------------------------------------------ REPs */

    /** the REP-P of each establishment and the physical clocks with punches (only reads: the migration is a job) */
    @Transactional(readOnly = true)
    public RepsDTO reps() {
        List<FiscalDAO.PunchSeriesRow> series = fiscal.punchSeries();
        Map<String, ArpSeriesRow> arpBySerial = new HashMap<>();
        for (ArpSeriesRow a : fiscal.arpSeries()) arpBySerial.put(a.serial(), a);
        List<RepDTO> items = new ArrayList<>(repPItems(arpBySerial));
        items.addAll(clockItems(series));
        return new RepsDTO(items, config());
    }

    private List<RepDTO> repPItems(Map<String, ArpSeriesRow> arpBySerial) {
        List<CompanyRow> companies = new ArrayList<>(arpDao.companies());
        companies.sort(Comparator.comparing(c -> text(c.name())));
        List<RepDTO> out = new ArrayList<>();
        for (CompanyRow e : companies) {
            String serial = AfdLayout.companySerial(e.cnpj(), e.cpf());
            if (serial == null) continue;
            ArpSeriesRow a = arpBySerial.get(serial);
            out.add(new RepDTO(
                    serial,
                    "repp",
                    e.id(),
                    e.name(),
                    null,
                    null,
                    a == null ? 0 : a.punches(),
                    a == null ? 0L : a.records(),
                    a == null || a.nsr() == null ? 0 : a.nsr(),
                    a == null || a.first() == null ? "" : a.first().toString(),
                    a == null || a.last() == null ? "" : a.last().toString(),
                    null));
        }
        return out;
    }

    /** physical clocks: NSR per device; the type comes from the AFD import (reps_api) */
    private List<RepDTO> clockItems(List<FiscalDAO.PunchSeriesRow> series) {
        Map<String, String> types = arp.clockTypes();
        List<RepDTO> out = new ArrayList<>();
        for (FiscalDAO.PunchSeriesRow x : series) {
            String serial = text(x.serial());
            if (REPP_SERIAL.matcher(serial).find() || serial.equals("WEB") || serial.equals("APK")) continue;
            String t = types.get(serial);
            String type = "REP-1510".equals(t)
                    ? "rep1510"
                    : t != null || REPC_SERIAL.matcher(serial).find() ? "repc" : "legacy";
            Long nsr = fiscal.maxClockNsr(serial);
            out.add(new RepDTO(
                    serial,
                    type,
                    null,
                    null,
                    x.manufacturer(),
                    x.model(),
                    x.punches(),
                    null,
                    nsr == null ? 0 : nsr,
                    x.first() == null ? null : x.first().toString(),
                    x.last() == null ? null : x.last().toString(),
                    t != null));
        }
        return out;
    }

    /* ------------------------------------------------------------------ configuration */

    public CertificateDTO certificate() {
        return signature.situation();
    }

    @Transactional(readOnly = true)
    public FiscalConfigDTO config() {
        ArpDAO.ConfigRow c = arp.config();
        return new FiscalConfigDTO(c.inpi(), c.responsibleCpf(), c.location());
    }

    /** only an administrator without company restriction changes the REP-P configuration */
    @Transactional
    public FiscalConfigDTO saveConfig(FiscalConfigSaveDTO body, CredentialsDTO who) {
        if (who.companyIds() != null)
            throw new BusinessException(
                    "Somente administrador (sem restrição de empresa) altera a configuração do REP-P.");
        String inpi = digits(body.inpi());
        if (inpi.length() > 17) inpi = inpi.substring(0, 17);
        String cpf = digits(body.responsibleCpf());
        if (!cpf.isEmpty() && cpf.length() != 11)
            throw new BusinessException("CPF do responsável deve ter 11 dígitos.");
        String location = text(body.location()).trim();
        if (location.length() > 100) location = location.substring(0, 100);
        String by = text(who.login());
        arpDao.saveConfig(
                inpi.isEmpty() ? null : inpi,
                cpf.isEmpty() ? null : cpf,
                location.isEmpty() ? null : location,
                by.length() > 80 ? by.substring(0, 80) : by);
        return config();
    }

    /* ------------------------------------------------------------------ AEJ */

    public FiscalFileDTO aej(AejRequestDTO body, CredentialsDTO who) {
        validatePeriod(body.start(), body.end());
        scope.checkCompany(who, body.companyId());
        Company company = company(body.companyId());
        FiscalDAO.AejRow r = runAej(company.id(), body.start(), body.end());
        if (r == null) throw new IllegalStateException("prc_aej_arquivo returned no row");
        if (r.message() != null && !r.message().isEmpty())
            throw new BusinessException("Erro na geração do AEJ: " + r.message());
        List<String> rows = new ArrayList<>(Arrays.asList(text(r.result()).split("\r\n", -1)));
        Set<Integer> people = new HashSet<>();
        if (body.employeeIds() != null) for (Integer x : body.employeeIds()) if (x != null && x != 0) people.add(x);
        if (!people.isEmpty()) rows = filterAej(rows, people);
        List<String> warnings = aejWarnings(rows);
        String name = "AEJ_" + company.doc() + "_" + compact(body.start()) + "_" + compact(body.end()) + ".txt";
        String content = String.join("\r\n", rows);
        return signed(name, content, warnings, rows.size(), null, null, null, null, AfdLayout.utf8(content), false);
    }

    /** the AEJ routine creates temporary tables: it runs in its own transaction, always rolled back */
    private FiscalDAO.AejRow runAej(int companyId, LocalDate start, LocalDate end) {
        TransactionTemplate t = new TransactionTemplate(transactionManager);
        return t.execute(status -> {
            status.setRollbackOnly();
            return fiscal.aej(companyId, start, end);
        });
    }

    /** keeps only the person records (03, 05, 06, 07) of the chosen employees and recounts the 99 trailer */
    static List<String> filterAej(List<String> rows, Set<Integer> people) {
        List<String> kept = new ArrayList<>();
        for (String l : rows) if (!AEJ_PERSON_RECORD.matcher(l).find() || people.contains(personOf(l))) kept.add(l);
        List<String> out = new ArrayList<>();
        for (String l : kept) {
            if (!l.startsWith("99|")) {
                out.add(l);
                continue;
            }
            StringBuilder t = new StringBuilder("99|");
            for (int i = 0; i < AEJ_TYPES.size(); i++) {
                String type = AEJ_TYPES.get(i);
                if (i > 0) t.append('|');
                t.append(kept.stream().filter(x -> x.startsWith(type + "|")).count());
            }
            out.add(t.append('|').toString());
        }
        return out;
    }

    private static Integer personOf(String line) {
        String[] p = line.split("\\|", -1);
        try {
            return p.length > 1 ? Integer.valueOf(p[1].trim()) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static List<String> aejWarnings(List<String> rows) {
        List<String> warnings = new ArrayList<>();
        long withoutCpf =
                rows.stream().filter(l -> AEJ_NO_CPF.matcher(l).find()).count();
        if (withoutCpf > 0)
            warnings.add(withoutCpf + " vínculo(s) estão sem CPF no cadastro (registro 03). O validador do MTE exige"
                    + " CPF: complete o cadastro dessas pessoas.");
        if (rows.stream().noneMatch(l -> l.startsWith("05|")))
            warnings.add("Nenhuma marcação no período para os filtros escolhidos.");
        return warnings;
    }

    /* ------------------------------------------------------------------ AFD */

    @Transactional
    public FiscalFileDTO afd(AfdRequestDTO body, CredentialsDTO who) {
        String serial = text(body.serial()).trim();
        boolean repPEstablishment = REPP_SERIAL.matcher(serial).find();
        if (!repPEstablishment) validatePeriod(body.start(), body.end()); // REP-P: the whole ARP of the establishment
        if (serial.isEmpty()) throw new BusinessException("Escolha o REP (relógio) ou o ponto web.");
        scope.checkCompany(who, body.companyId());
        Company e = company(body.companyId());
        if (e.doc().isEmpty()) throw new BusinessException("A empresa está sem CNPJ/CPF no cadastro.");
        if (repPEstablishment) return repPAfd(serial, e);
        return rebuiltAfd(serial, e, body);
    }

    private FiscalFileDTO repPAfd(String serial, Company e) {
        if (!serial.equals("RP" + e.doc()))
            throw new BusinessException("Este REP-P é de outro estabelecimento: escolha a empresa dona do CNPJ/CPF.");
        ArpRecordService.AfdFile g =
                arp.afd(new Establishment(e.id(), e.name(), e.type(), e.doc(), e.cno(), serial), arpDao.now());
        return signedAfd(
                g.fileName(), g.content(), g.warnings(), g.records(), g.punches(), g.firstNsr(), g.lastNsr(), null);
    }

    /** physical clock (REP-C/1510) or the old web/app series: rebuilt from the imported punches of the period */
    private FiscalFileDTO rebuiltAfd(String serial, Company e, AfdRequestDTO body) {
        Owners owners = owners(fiscal.companyPeople(e.id()));
        List<ClockPunchRow> punches = fiscal.clockPunches(serial, body.start(), body.end());
        String clockType = arp.clockTypes().get(serial);
        boolean repP = clockType == null && !REPC_SERIAL.matcher(serial).find();
        Rebuilt r = rebuildRecords(punches, owners, repP);
        List<String> warnings = rebuiltWarnings(r);
        ClockPunchRow first = punches.isEmpty() ? null : punches.get(0);
        String manufacturer = first == null ? "" : (text(first.manufacturer()) + " " + text(first.model())).trim();
        String head = "000000000" + "1" + e.type() + AfdLayout.doc(e.doc(), 14)
                + (e.cno().isEmpty() ? pad("", 14) : num(e.cno(), 14)) + pad(e.name(), 150)
                + (repP ? num(body.inpi(), 17) : num(serial, 17)) + body.start() + body.end()
                + dh(arpDao.now()) + AfdLayout.LAYOUT + AfdLayout.DEVELOPER_TYPE + num(AfdLayout.DEVELOPER_DOC, 14)
                + pad(repP ? "" : manufacturer, 30);
        List<String> rows = new ArrayList<>();
        rows.add(head + crc16(head));
        rows.addAll(r.lines());
        rows.add(ArpRecordService.trailer(r.types()));
        rows.add(pad(AfdLayout.SIGNATURE_LINE, 100));
        if (repP && text(body.inpi()).isEmpty())
            warnings.add("Informe o número de registro do programa (REP-P) no INPI para o cabeçalho; foi gerado com"
                    + " zeros.");
        warnings.add(
                repP
                        ? "Série antiga do ponto web/app (antes da adequação à Portaria): arquivo reconstruído, sem os"
                                + " registros 2 e 5 e com NSR por coletor. Para a fiscalização use o REP-P do estabelecimento."
                        : ("REP-1510".equals(clockType) ? "Relógio da Portaria 1510" : "Relógio físico (REP-C)")
                                + ": o NSR é o do próprio aparelho (contado só nele) e o AFD oficial é o gravado no relógio."
                                + " Este arquivo é reconstruído a partir das marcações importadas.");
        String name =
                "AFD" + (repP ? "REPP" : serial) + "_" + compact(body.start()) + "_" + compact(body.end()) + ".txt";
        return signedAfd(
                name, String.join("\r\n", rows) + "\r\n", warnings, r.lines().size(), null, null, null, r.outside());
    }

    /** employees of the company by PIS, CPF and id */
    record Owners(
            Map<String, PersonDocsRow> byPis, Map<String, PersonDocsRow> byCpf, Map<Integer, PersonDocsRow> byId) {}

    private static Owners owners(List<PersonDocsRow> people) {
        Map<String, PersonDocsRow> byPis = new HashMap<>(), byCpf = new HashMap<>();
        Map<Integer, PersonDocsRow> byId = new HashMap<>();
        for (PersonDocsRow p : people) {
            if (p.pis() != null && p.pis() != 0) byPis.put(noLeadingZeros(digits(p.pis())), p);
            if (!p.cpf().isEmpty()) byCpf.put(noLeadingZeros(p.cpf()), p);
            byId.put(p.employeeId(), p);
        }
        return new Owners(byPis, byCpf, byId);
    }

    /** the rebuilt records and what was left out */
    record Rebuilt(List<String> lines, List<Integer> types, int withoutCpf, int outside, int anonymous) {}

    static Rebuilt rebuildRecords(List<ClockPunchRow> punches, Owners owners, boolean repP) {
        List<String> lines = new ArrayList<>();
        List<Integer> types = new ArrayList<>();
        int withoutCpf = 0, outside = 0, anonymous = 0;
        String previousHash = "";
        for (ClockPunchRow m : punches) {
            String pis = noLeadingZeros(digits(m.pis()));
            String cpfN = noLeadingZeros(digits(m.cpf()));
            PersonDocsRow p = !cpfN.isEmpty() ? owners.byCpf().get(cpfN) : null;
            if (p == null && !pis.isEmpty()) p = owners.byPis().get(pis);
            if (p == null && m.employeeId() != null && m.employeeId() != 0)
                p = owners.byId().get(m.employeeId());
            if (p == null) {
                if (cpfN.isEmpty() && pis.isEmpty() && (m.employeeId() == null || m.employeeId() == 0)) anonymous++;
                else outside++;
                continue;
            }
            String cpf = !p.cpf().isEmpty() ? p.cpf() : cpfN;
            if (cpf.isEmpty()) {
                withoutCpf++;
                continue;
            }
            if (repP) {
                LocalDateTime recorded = m.recordedAt() != null ? m.recordedAt() : m.punchTime();
                String base = num(m.nsr(), 9) + "7" + dh(m.punchTime()) + num(cpf, 12) + dh(recorded) + "02" + "0";
                String hash = AfdLayout.sha256Latin1(base + previousHash);
                previousHash = hash;
                lines.add(base + hash);
                types.add(7);
            } else {
                String base = num(m.nsr(), 9) + "3" + dh(m.punchTime()) + num(cpf, 12);
                lines.add(base + crc16(base));
                types.add(3);
            }
        }
        return new Rebuilt(lines, types, withoutCpf, outside, anonymous);
    }

    private static List<String> rebuiltWarnings(Rebuilt r) {
        List<String> warnings = new ArrayList<>();
        if (r.anonymous() > 0)
            warnings.add(
                    r.anonymous() + " batida(s) deste relógio no período foram gravadas sem CPF, sem PIS e sem"
                            + " vínculo com colaborador (registradas antes da correção do ponto web) e não podem entrar no AFD.");
        if (r.withoutCpf() > 0)
            warnings.add(r.withoutCpf() + " marcação(ões) ficaram fora porque o colaborador está sem CPF no cadastro."
                    + " Complete o CPF e gere de novo.");
        if (r.lines().isEmpty())
            warnings.add("Nenhuma marcação desse REP para colaboradores desta empresa no período.");
        return warnings;
    }

    /* ------------------------------------------------------------------ helpers */

    private Company company(Integer id) {
        CompanyRow e = id == null ? null : arpDao.company(id);
        if (e == null) throw new BusinessException("Escolha a empresa.");
        String cnpj = AfdLayout.cnpj(e.cnpj()), cpf = digits(e.cpf());
        return new Company(
                e.id(), e.name(), !cnpj.isEmpty() ? "1" : "2", !cnpj.isEmpty() ? cnpj : cpf, digits(e.cno()));
    }

    private static void validatePeriod(LocalDate start, LocalDate end) {
        if (start == null || end == null) throw new BusinessException("Informe a data inicial e a final.");
        if (start.isAfter(end)) throw new BusinessException("A data inicial não pode ser maior que a final.");
    }

    private static String compact(LocalDate d) {
        return d.toString().replace("-", "");
    }

    private static String noLeadingZeros(String s) {
        return s.replaceFirst("^0+", "");
    }

    /** AFD in ISO-8859-1 (the encoding of the SHA-256 hashes and the fixed widths): the screen saves exactly these bytes */
    private FiscalFileDTO signedAfd(
            String name,
            String content,
            List<String> warnings,
            int records,
            Integer punches,
            Long firstNsr,
            Long lastNsr,
            Integer ignored) {
        return signed(
                name,
                content,
                warnings,
                records,
                punches,
                firstNsr,
                lastNsr,
                ignored,
                AfdLayout.latin1Bytes(content),
                true);
    }

    /** the detached CAdES signature of the same bytes the screen saves; without a certificate, the first warning says so */
    private FiscalFileDTO signed(
            String name,
            String content,
            List<String> warnings,
            int records,
            Integer punches,
            Long firstNsr,
            Long lastNsr,
            Integer ignored,
            byte[] bytes,
            boolean withFile) {
        String p7s = signature.sign(bytes);
        List<String> w = new ArrayList<>(warnings);
        if (p7s == null) w.addFirst(UNSIGNED_WARNING);
        return new FiscalFileDTO(
                name,
                content,
                w,
                records,
                punches,
                firstNsr,
                lastNsr,
                ignored,
                withFile ? Base64.getEncoder().encodeToString(bytes) : null,
                p7s,
                p7s == null ? null : name + ".p7s");
    }
}
