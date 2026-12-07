package com.projecterp.ponto.services.imports;

import com.projecterp.ponto.dao.imports.ImportDAO.Target;
import com.projecterp.ponto.dao.imports.SaturnoDAO.Registration;
import com.projecterp.ponto.dtos.imports.RegistrationImportResultDTO;
import com.projecterp.ponto.dtos.imports.RegistrationImportResultDTO.Count;
import com.projecterp.ponto.exceptions.BusinessException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/*
 * One run of the registration import on the target tenant (inside its transaction): companies (by CNPJ, without it by
 * company name), departments, cost centers and jobs (by description and company), schedules (by code) and employees
 * (skipping who already exists by badge or active CPF), with their documents. A row of the Saturno is copied by the
 * columns that exist in the target (without the identity), with its foreign keys fixed to the target ids.
 * Not a bean: ImportService creates one per import.
 */
final class RegistrationImporter {
    /** most skip reasons sent back */
    static final int MAX_REASONS = 50;

    /** the Saturno user table: an unknown user becomes the first one (other unknown references become null) */
    static final String USER_TABLE = "usuario";

    private final Target target;
    private final Registration data;
    private final Map<String, List<Target.Column>> columns = new HashMap<>();
    private final Map<String, Target.ForeignKey> foreignKeys = new HashMap<>();
    private final Map<String, Set<String>> referenceCache = new HashMap<>();

    private final int[] companies = new int[2];
    private final int[] departments = new int[2];
    private final int[] costCenters = new int[2];
    private final int[] jobs = new int[2];
    private final int[] schedules = new int[2];
    private int imported;
    private int skipped;
    private final List<String> reasons = new ArrayList<>();

    private final Map<String, Object> companyIds = new LinkedHashMap<>();
    private final Map<String, Object> departmentIds = new LinkedHashMap<>();
    private final Map<String, Object> costCenterIds = new LinkedHashMap<>();
    private final Map<String, Object> jobIds = new LinkedHashMap<>();
    private final Map<String, Object> scheduleIds = new LinkedHashMap<>();
    private Object defaultCompany;

    RegistrationImporter(Target target, Registration data) {
        this.target = target;
        this.data = data;
    }

    /** validate the defaults, read the target structure, import each group and answer the counts */
    RegistrationImportResultDTO run(Integer parameterCode, Integer scheduleCode, boolean simulate) {
        Integer parameterId = parameterCode == null ? null : target.parameterId(parameterCode);
        if (parameterId == null) throw new BusinessException("Escolha o parâmetro padrão.");
        Integer defaultSchedule = scheduleCode == null ? null : target.scheduleId(scheduleCode);
        if (defaultSchedule == null) throw new BusinessException("Escolha o horário padrão.");
        readTargetStructure();
        importCompanies();
        importDescribed(
                "hs_tb_01060",
                data.departments(),
                "pk_id_tb_01060",
                "ds_des_tb_01060",
                "fk_ide_tb_01050",
                "ck_excl_tb_01060",
                departments,
                departmentIds);
        importDescribed(
                "hs_tb_01150",
                data.costCenters(),
                "pk_id_01150",
                "ds_desc_01150",
                "fk_enpr_01050",
                "ck_excl_01150",
                costCenters,
                costCenterIds);
        importDescribed(
                "hs_tb_01160", data.jobs(), "pk_id_01160", "ds_desc_01160", null, "ck_excl_01160", jobs, jobIds);
        importSchedules();
        importEmployees(parameterId, defaultSchedule);
        return new RegistrationImportResultDTO(
                simulate,
                count(companies),
                count(departments),
                count(costCenters),
                count(jobs),
                count(schedules),
                new RegistrationImportResultDTO.Employees(imported, skipped, List.copyOf(reasons)));
    }

    /* ------------------------------------------------------------------ steps */

    private void readTargetStructure() {
        for (Target.Column c : target.columns())
            columns.computeIfAbsent(c.table(), k -> new ArrayList<>()).add(c);
        for (Target.ForeignKey fk : target.foreignKeys()) foreignKeys.put(fk.table() + "." + fk.column(), fk);
    }

    /** companies by CNPJ (without it, by company name); a code already used gets the next free code */
    private void importCompanies() {
        List<Target.Company> existing = new ArrayList<>(target.companies());
        int nextCode = target.maxCompanyCode() + 1;
        for (Map<String, Object> e : data.companies()) {
            String cnpj = cnpj(e.get("ds_cnpj_tb_01050"));
            String name = upperTrim(e.get("ds_rz_tb_01050"));
            Target.Company match = existing.stream()
                    .filter(t -> !cnpj.isEmpty()
                            ? cnpj(t.cnpj()).equals(cnpj)
                            : upperTrim(t.name()).equals(name))
                    .findFirst()
                    .orElse(null);
            if (match != null) {
                companyIds.put(key(e.get("pk_id_tb_01050")), match.id());
                companies[1]++;
                continue;
            }
            Object sourceCode = e.get("cd_cod_tb_01050");
            boolean codeUsed = existing.stream().anyMatch(t -> sameNumber(t.code(), sourceCode));
            Object code = codeUsed ? nextCode++ : sourceCode;
            Map<String, Object> fixed = new HashMap<>();
            fixed.put("cd_cod_tb_01050", code);
            fixed.put("ck_exc_tb_01050", false);
            Object id = insert("hs_tb_01050", e, fixed);
            existing.add(
                    new Target.Company(toInteger(id), (String) text(e.get("ds_cnpj_tb_01050")), name, toInteger(code)));
            companyIds.put(key(e.get("pk_id_tb_01050")), id);
            companies[0]++;
        }
        defaultCompany = first(companyIds);
        if (!hasValue(defaultCompany))
            defaultCompany = existing.isEmpty() ? null : existing.getFirst().id();
    }

    /** departments, cost centers and jobs by description (and company, when the table has one) */
    private void importDescribed(
            String table,
            List<Map<String, Object>> rows,
            String pk,
            String description,
            String company,
            String deleted,
            int[] count,
            Map<String, Object> ids) {
        List<Target.Described> existing = new ArrayList<>(target.described(table, pk, description, company, deleted));
        for (Map<String, Object> x : rows) {
            // without a company in the source (shared among companies) it stays without company
            Object targetCompany = company != null && x.get(company) != null
                    ? orElse(companyIds.get(key(x.get(company))), defaultCompany)
                    : null;
            Integer companyId = targetCompany == null ? null : toInteger(targetCompany);
            String desc = upperTrim(x.get(description));
            Target.Described match = existing.stream()
                    .filter(t -> upperTrim(t.description()).equals(desc)
                            && (company == null || Objects.equals(t.companyId(), companyId)))
                    .findFirst()
                    .orElse(null);
            if (match != null) {
                ids.put(key(x.get(pk)), match.id());
                count[1]++;
                continue;
            }
            Map<String, Object> fixed = new HashMap<>();
            fixed.put(deleted, false);
            if (company != null) fixed.put(company, targetCompany);
            Object id = insert(table, x, fixed);
            existing.add(new Target.Described(toInteger(id), (String) text(x.get(description)), companyId));
            ids.put(key(x.get(pk)), id);
            count[0]++;
        }
    }

    /** schedules by code */
    private void importSchedules() {
        List<Target.Schedule> existing = new ArrayList<>(target.schedules());
        for (Map<String, Object> h : data.schedules()) {
            Target.Schedule match = existing.stream()
                    .filter(t -> sameNumber(t.code(), h.get("cd_codigo")))
                    .findFirst()
                    .orElse(null);
            if (match != null) {
                scheduleIds.put(key(h.get("pk_id_01140")), match.id());
                schedules[1]++;
                continue;
            }
            Object id = insert("hs_tb_01140", h, Map.of("ck_excluido", false));
            existing.add(new Target.Schedule(toInteger(id), toInteger(h.get("cd_codigo"))));
            scheduleIds.put(key(h.get("pk_id_01140")), id);
            schedules[0]++;
        }
    }

    /** employees (skipping who exists by badge or active CPF) and their documents */
    private void importEmployees(Integer parameterId, Integer defaultSchedule) {
        Set<String> badges = new HashSet<>();
        Set<String> cpfs = new HashSet<>();
        for (Target.Employee p : target.employees()) {
            badges.add(p.badge());
            String cpf = last11(digits(p.cpf()));
            if (cpf.length() == 11) cpfs.add(cpf);
        }
        Map<String, Map<String, Object>> documents = new HashMap<>();
        for (Map<String, Object> d : data.documents()) documents.put(key(d.get("fk_id_tb_01170")), d);
        for (Map<String, Object> p : data.employees()) {
            Map<String, Object> doc = documents.get(key(p.get("pk_id_hs_tb_01170")));
            String cpf = last11(digits(doc == null ? null : doc.get("ds_cpf_numero")));
            String badge = String.valueOf(text(p.get("nm_codch_hs_tb_01170")));
            String reason = skipReason(badges, cpfs, badge, cpf, p);
            if (reason != null) {
                skipped++;
                if (reasons.size() < MAX_REASONS)
                    reasons.add(text(p.get("ds_nome_hs_tb_01170")) + " (crachá " + badge + "): " + reason);
                continue;
            }
            Object id = insert("hs_tb_01170", p, employeeFixed(p, parameterId, defaultSchedule));
            badges.add(badge);
            if (cpf.length() == 11) cpfs.add(cpf);
            if (doc != null) {
                Map<String, Object> fixed = new HashMap<>();
                fixed.put("fk_id_tb_01170", id);
                fixed.put("ds_cpf_numero", digits(doc.get("ds_cpf_numero")));
                insert("hs_tb_01175", doc, fixed);
            }
            imported++;
        }
    }

    private static String skipReason(
            Set<String> badges, Set<String> cpfs, String badge, String cpf, Map<String, Object> p) {
        if (badges.contains(badge)) return "crachá já existe";
        if (cpf.length() == 11 && cpfs.contains(cpf) && !hasValue(p.get("ck_dplv_hs_tb_01170")))
            return "CPF já cadastrado";
        return null;
    }

    /** the target ids of the employee (mapped, or the first imported one), the defaults and the cleared links */
    private Map<String, Object> employeeFixed(Map<String, Object> p, Integer parameterId, Integer defaultSchedule) {
        Map<String, Object> f = new HashMap<>();
        f.put("fk_empr_hs_tb_01170", orElse(companyIds.get(key(p.get("fk_empr_hs_tb_01170"))), defaultCompany));
        f.put("fk_dpt_hs_tb_01170", orElse(departmentIds.get(key(p.get("fk_dpt_hs_tb_01170"))), first(departmentIds)));
        f.put(
                "fk_ctrc_hs_tb_01170",
                orElse(costCenterIds.get(key(p.get("fk_ctrc_hs_tb_01170"))), first(costCenterIds)));
        f.put("fk_carg_hs_tb_01170", orElse(jobIds.get(key(p.get("fk_carg_hs_tb_01170"))), first(jobIds)));
        f.put("fk_hor_hs_tb_01140", orElse(scheduleIds.get(key(p.get("fk_hor_hs_tb_01140"))), defaultSchedule));
        f.put("fk_prd_hs_tb_01120", parameterId);
        for (String c : List.of(
                "fk_hr_alt1_hs_tb_01140",
                "fk_hr_alt2_hs_tb_01140",
                "fk_hr_alt3_hs_tb_01140",
                "fk_scal_hs_tb_01140",
                "fk_localizacao_tb_01400")) f.put(c, null);
        f.put("ck_excl_01170", false);
        return f;
    }

    /* ------------------------------------------------------------------ copying one row */

    /** inserts a Saturno row: only target columns, without the identity, foreign keys fixed; returns the new id */
    private Object insert(String table, Map<String, Object> row, Map<String, Object> fixed) {
        List<Target.Column> cols = columns.getOrDefault(table, List.of());
        Map<String, Object> values = new LinkedHashMap<>();
        String identity = null;
        for (Target.Column col : cols) {
            if (col.identity()) {
                if (identity == null) identity = col.name();
                continue;
            }
            String c = col.name();
            boolean isFixed = fixed.containsKey(c);
            if (!isFixed && !row.containsKey(c)) continue;
            Object v = isFixed ? fixed.get(c) : row.get(c);
            if (v instanceof Boolean b && !col.type().equals("boolean")) v = b ? 1 : 0; // SQL Server bit in a number
            if (!isFixed && v != null) v = fixForeignKey(table, c, v);
            values.put(c, bindValue(v));
        }
        Object id = target.insert(table, values, identity);
        if (identity == null) return null;
        references(table, identity, null).add(String.valueOf(text(id)));
        return id;
    }

    /** a reference that does not exist in the target becomes null (the user table: its first user) */
    private Object fixForeignKey(String table, String column, Object v) {
        Target.ForeignKey fk = foreignKeys.get(table + "." + column);
        if (fk == null) return v;
        if (references(fk.refTable(), fk.refColumn(), fk.refSchema()).contains(String.valueOf(text(v)))) return v;
        return fk.refTable().equals(USER_TABLE)
                ? target.firstValue(fk.refSchema(), fk.refTable(), fk.refColumn())
                : null;
    }

    private Set<String> references(String table, String column, String schema) {
        return referenceCache.computeIfAbsent(
                table + "." + column, k -> new HashSet<>(target.referenceValues(schema, table, column)));
    }

    /** the value sent to the database: text (numbers without trailing zeros, see text), booleans as they are */
    static Object bindValue(Object v) {
        if (v == null || v instanceof Boolean) return v;
        return text(v);
    }

    /** the text of a value: a number in plain notation without trailing zeros (5.0 -> "5"), the rest as text */
    static Object text(Object v) {
        if (v == null) return null;
        if (v instanceof BigDecimal d) return plain(d);
        if (v instanceof Double || v instanceof Float) return plain(BigDecimal.valueOf(((Number) v).doubleValue()));
        if (v instanceof Number n) return String.valueOf(n.longValue());
        return String.valueOf(v);
    }

    private static String plain(BigDecimal d) {
        return d.signum() == 0 ? "0" : d.stripTrailingZeros().toPlainString();
    }

    /* ------------------------------------------------------------------ small helpers */

    /** map key of a source id (Integer and Long of the same number are the same key) */
    private static String key(Object v) {
        return String.valueOf(text(v));
    }

    private static Count count(int[] c) {
        return new Count(c[0], c[1]);
    }

    private static Object first(Map<String, Object> m) {
        return m.isEmpty() ? null : m.values().iterator().next();
    }

    private static Object orElse(Object v, Object other) {
        return hasValue(v) ? v : other;
    }

    /** a value that counts as filled: null, false, a zero number and the empty text do not */
    static boolean hasValue(Object v) {
        if (v == null) return false;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.doubleValue() != 0;
        return !(v instanceof String s) || !s.isEmpty();
    }

    private static boolean sameNumber(Object a, Object b) {
        BigDecimal x = number(a);
        BigDecimal y = number(b);
        return x != null && y != null && x.compareTo(y) == 0;
    }

    private static BigDecimal number(Object v) {
        if (v == null) return null;
        try {
            return new BigDecimal(String.valueOf(text(v)).trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer toInteger(Object v) {
        BigDecimal n = number(v);
        return n == null ? null : n.intValue();
    }

    private static String upperTrim(Object v) {
        return v == null ? "" : String.valueOf(text(v)).trim().toUpperCase(Locale.ROOT);
    }

    private static String cnpj(Object v) {
        return upperTrim(v).replaceAll("[^0-9A-Z]", "");
    }

    private static String digits(Object v) {
        return v == null ? "" : String.valueOf(text(v)).replaceAll("[^0-9]", "");
    }

    private static String last11(String s) {
        return s.length() > 11 ? s.substring(s.length() - 11) : s;
    }
}
