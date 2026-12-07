package com.projecterp.ponto.services.tenants;

import com.projecterp.ponto.dao.tenants.TenantProvisioningDAO;
import com.projecterp.ponto.dao.tenants.TenantsDAO;
import com.projecterp.ponto.dtos.tenants.TenantCreateDTO;
import com.projecterp.ponto.dtos.tenants.TenantJobDTO;
import com.projecterp.ponto.exceptions.BusinessException;
import com.projecterp.ponto.exceptions.ConflictException;
import com.projecterp.ponto.exceptions.ExUtils;
import com.projecterp.ponto.exceptions.NotFoundException;
import com.projecterp.ponto.security.Credentials;
import com.projecterp.ponto.security.CredentialsDTO;
import com.projecterp.ponto.services.jobs.JobRegistry;
import com.projecterp.ponto.utils.CpfUtils;
import com.projecterp.ponto.utils.DateUtils;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/*
 * Creation of a new client tenant (master only), in the background with progress (GET /api/admin/tenants/jobs/{id}):
 *   1. an empty schema in the template's database and its whole structure by Flyway (db/base: V1 is the structure) — no more
 *      pg_dump/psql of the template;
 *   2a. without origin: the configuration registrations of the template (events, parameters, schedules, calendars...),
 *       optionally a sample company with three employees, their punches of the last 7 days and the calculation;
 *   2b. with origin: the full import of a Saturno database (SaturnoImport).
 * Any failure drops the new schema and its tenants_api row. One creation at a time; the progress lives in memory (a
 * restart loses it, the tenant itself is either complete or rolled back).
 */
@Service
@Slf4j
public class TenantCreationService {
    static final Pattern ID = Pattern.compile("^[a-z][a-z0-9_]{2,29}\\z");
    static final Pattern ORIGIN = Pattern.compile("^[A-Za-z0-9_\\-]{1,100}\\z");
    static final Pattern SERVER = Pattern.compile("^[A-Za-z0-9_.\\-\\\\,]{1,120}\\z");
    static final int MAX_LABEL = 100;
    static final int SAMPLE_DAYS = 7;
    static final String SCHEMA_PREFIX = "projecterp_";

    /** tables that are personal data, punches, calculation results, logs or API tables: never copied from the template */
    /**
     * The ONLY tables a new tenant copies from the template (allowlist, versioned here): configuration and support
     * tables of the Saturno (events, parameters, schedules, calendars, cities, profiles, reports...). A table that is
     * not listed is never copied, so a new table with personal data cannot leak into new tenants by accident. The list
     * is exactly what was copied on 25/11/2026 (every structure table outside DO_NOT_COPY and *_api), minus the
     * per-person tables that were empty in the template (medical leaves, closing per person, drivers, user hierarchy,
     * bank-hour history): nothing a new tenant gets changed. Empty tables are skipped at copy time, as before. Added
     * later: event_kinds (V49, the categories of the events of hs_tb_01100; the copy keeps the ids, so they still match).
     */
    static final Set<String> CONFIGURATION_TABLES = Set.of(
            "cad_feriados_base",
            "config_http_request",
            "config_http_request_item",
            "event_kinds",
            "feriados_api_cache",
            "grupo_ponte",
            "grupo_trabalho",
            "grupos_eventos",
            "grupos_eventos_item",
            "hs_tb_01000",
            "hs_tb_01010",
            "hs_tb_01011",
            "hs_tb_01020",
            "hs_tb_01030",
            "hs_tb_01031",
            "hs_tb_01032",
            "hs_tb_01070",
            "hs_tb_01080",
            "hs_tb_01090",
            "hs_tb_01100",
            "hs_tb_01101",
            "hs_tb_01102",
            "hs_tb_01103",
            "hs_tb_01104",
            "hs_tb_01120",
            "hs_tb_01121",
            "hs_tb_01122",
            "hs_tb_01123",
            "hs_tb_01124",
            "hs_tb_01125",
            "hs_tb_01126",
            "hs_tb_01130",
            "hs_tb_01131",
            "hs_tb_01140",
            "hs_tb_01160",
            "hs_tb_01180",
            "hs_tb_01190",
            "hs_tb_01191",
            "hs_tb_01200",
            "hs_tb_01201",
            "hs_tb_01210",
            "hs_tb_01300",
            "hs_tb_01301",
            "hs_tb_01302",
            "hs_tb_01303",
            "hs_tb_01304",
            "hs_tb_01305",
            "hs_tb_01330",
            "hs_tb_01331",
            "hs_tb_01340",
            "hs_tb_01350",
            "hs_tb_01351",
            "hs_tb_01352",
            "hs_tb_01353",
            "hs_tb_01354",
            "hs_tb_01360",
            "hs_tb_01361",
            "hs_tb_01370",
            "hs_tb_01371",
            "hs_tb_01380",
            "hs_tb_01381",
            "hs_tb_01382",
            "hs_tb_01383",
            "hs_tb_01384",
            "hs_tb_01385",
            "hs_tb_01386",
            "hs_tb_01387",
            "hs_tb_01388",
            "hs_tb_01400",
            "hs_tb_01401",
            "hs_tb_01410",
            "hs_tb_01420",
            "hs_tb_01500",
            "hs_tb_01510",
            "hs_tb_01700",
            "hs_tb_01701",
            "hs_tb_02000",
            "hs_tb_02001",
            "hs_tb_02020",
            "hs_tb_02040",
            "hs_tb_02041",
            "hs_tb_02042",
            "hs_tb_03001",
            "hs_tb_03002",
            "hs_tb_03003",
            "hs_tb_03004",
            "hs_tb_03005",
            "hs_tb_03007",
            "hs_tb_03008",
            "hs_tb_90010",
            "hs_tb_90020",
            "hs_tb_90021",
            "hs_tb_90022",
            "hs_tb_90030",
            "hs_tb_90031",
            "hs_tb_90032",
            "hs_tb_90033",
            "hs_tb_90040",
            "hs_tb_90050",
            "incons_grp_evento",
            "relatorios_personalizados",
            "tab_agrupamentos",
            "tab_conf_geral_ind",
            "tab_conf_servicos");

    static final Set<String> DO_NOT_COPY = Set.of(
            "hs_tb_01050",
            "hs_tb_01060",
            "hs_tb_01150",
            "empresa_calendario",
            "hs_tb_01170",
            "hs_tb_01171",
            "hs_tb_01172",
            "hs_tb_01173",
            "hs_tb_01174",
            "hs_tb_01175",
            "hs_tb_01176",
            "hs_tb_01177",
            "hs_tb_01220",
            "hs_tb_01221",
            "hs_tb_01222",
            "hs_tb_01223",
            "hs_tb_01224",
            "hs_tb_01225",
            "hs_tb_01226",
            "hs_tb_01227",
            "hs_tb_01230",
            "hs_tb_01231",
            "hs_tb_01310",
            "hs_tb_01311",
            "hs_tb_01312",
            "hs_tb_01313",
            "hs_tb_01314",
            "hs_tb_01315",
            "hs_tb_01320",
            "hs_tb_01321",
            "hs_tb_01322",
            "hs_tb_01323",
            "hs_tb_01324",
            "hs_tb_01325",
            "hs_tb_01372",
            "hs_tb_02002",
            "hs_tb_02010",
            "hs_tb_02011",
            "hs_tb_01600",
            "hs_tb_01900",
            "hs_tb_01980",
            "hs_tb_01981",
            "hs_tb_01982",
            "hs_tb_01983",
            "hs_tb_01990",
            "hs_tb_03006",
            "hs_tb_09000",
            "hs_tb_01040",
            "faces",
            "usuario",
            "configuracao_ad",
            "dt_sat_config_api_exportacao",
            "dt_func_log_usuarios",
            "dt_evento_acao_log",
            "dt_hist_horario_fun",
            "inclui_pessoas_saturno");

    /** sample employees (fictitious, valid CPFs) and their department */
    static final List<TenantProvisioningDAO.SamplePerson> SAMPLE_PEOPLE = List.of(
            new TenantProvisioningDAO.SamplePerson("ANA EXEMPLO DA SILVA", "529.982.247-25", 1),
            new TenantProvisioningDAO.SamplePerson("BRUNO EXEMPLO SOUZA", "111.444.777-35", 2),
            new TenantProvisioningDAO.SamplePerson("CARLA EXEMPLO LIMA", "123.456.789-09", 2));

    private static final String[] WEEKDAY = {"dom", "seg", "ter", "qua", "qui", "sex", "sab"};
    private static final String[] PUNCH_COLUMNS = {"entrada", "saidarefeicao", "entradarefeicao", "saida"};
    private static final int LAST_MINUTE = 1439;

    private final TenantsDAO tenants;
    private final TenantProvisioningDAO provisioning;
    private final SaturnoImport saturno;
    /** finished creations stay this long in memory (the screen polls the job until it ends) */
    static final java.time.Duration KEEP_FINISHED = java.time.Duration.ofHours(6);

    private final JobRegistry<TenantJob> jobs = new JobRegistry<>(KEEP_FINISHED);

    public TenantCreationService(TenantsDAO tenants, TenantProvisioningDAO provisioning, SaturnoImport saturno) {
        this.tenants = tenants;
        this.provisioning = provisioning;
        this.saturno = saturno;
    }

    /** a creation request already checked */
    record NewTenant(String id, String label, String schema, String origin, String server, boolean sample) {}

    /* ---------------------------------------------------------------- start */
    public TenantJobDTO start(TenantCreateDTO body, CredentialsDTO who) {
        NewTenant t = validate(body);
        TenantsDAO.TenantRow template = tenants.find(TenantsService.templateTenant());
        if (template == null) throw new IllegalStateException("template tenant not configured");
        if (provisioning.schemaExists(template.database(), t.schema()))
            throw new ConflictException(
                    "O schema \"" + t.schema() + "\" já existe no banco. Escolha outro nome.", "SCHEMA_EXISTS");
        TenantJob job = newJob(t);
        job.step("Criando a estrutura da base (tabelas, funções e procedures)…");
        log.info("Tenant {} creation started by {}", t.id(), who.login());
        Thread.startVirtualThread(Credentials.wrap(who, () -> run(job, t, template))); // with the master who asked
        return job.snapshot();
    }

    static NewTenant validate(TenantCreateDTO body) {
        String id = trim(body.id()).toLowerCase(Locale.ROOT);
        String label = trim(body.label());
        label = label.length() > MAX_LABEL ? label.substring(0, MAX_LABEL) : label;
        String schema = (body.schema() == null || body.schema().isEmpty() ? SCHEMA_PREFIX + id : trim(body.schema()))
                .toLowerCase(Locale.ROOT); // empty = the default, as the legacy Js.or
        String origin = trim(body.origin());
        String server = trim(body.server());
        if (!origin.isEmpty() && !ORIGIN.matcher(origin).find())
            throw new BusinessException("Banco de origem inválido.");
        if (!server.isEmpty() && !SERVER.matcher(server).find())
            throw new BusinessException("Nome de servidor inválido.");
        if (!ID.matcher(id).find())
            throw new BusinessException(
                    "Identificador inválido: 3 a 30 caracteres, começando com letra (a-z, 0-9, _).");
        if (!ID.matcher(schema).find())
            throw new BusinessException(
                    "Nome de schema inválido: 3 a 30 caracteres, começando com letra (a-z, 0-9, _).");
        if (label.isEmpty()) throw new BusinessException("Informe o nome do cliente.");
        boolean sample = origin.isEmpty() && !Boolean.FALSE.equals(body.sample());
        return new NewTenant(id, label, schema, origin, server, sample);
    }

    private TenantJob newJob(NewTenant t) {
        if (tenants.find(t.id()) != null)
            throw new ConflictException("Já existe uma base com esse identificador.", "TENANT_EXISTS");
        return jobs.register(
                j -> true, // one creation at a time
                () -> new ConflictException("Já existe uma base sendo criada. Aguarde terminar.", "CREATION_RUNNING"),
                id -> new TenantJob(id, t.id(), t.schema(), t.origin().isEmpty() ? null : t.origin()));
    }

    public TenantJobDTO job(String id) {
        TenantJob j = jobs.find(id);
        if (j == null) throw new NotFoundException("Processo não encontrado (o servidor pode ter reiniciado).");
        return j.snapshot();
    }

    /* ---------------------------------------------------------------- the creation (background) */
    private void run(TenantJob job, NewTenant t, TenantsDAO.TenantRow template) {
        try {
            create(job, t, template);
            job.finish();
        } catch (RuntimeException e) {
            log.error(ExUtils.formatEx(e));
            job.fail(
                    e instanceof BusinessException || e instanceof IllegalStateException
                            ? e.getMessage()
                            : "Falha ao criar a base (detalhe no log do servidor).");
        }
    }

    private void create(TenantJob job, NewTenant t, TenantsDAO.TenantRow template) {
        try (TenantProvisioningDAO.Session s = provisioning.open(template.database())) {
            try {
                s.createStructure(t.schema());
                if (!t.origin().isEmpty()) {
                    saturno.load(job, s, t.schema(), t.origin(), t.server());
                    job.step("Ajustando as sequências…");
                    s.resetSequences(t.schema());
                    register(t, template);
                    job.step("Base \"" + t.label() + "\" pronta no schema " + t.schema() + ", com os dados de "
                            + t.origin() + ".");
                    return;
                }
                job.step("Copiando cadastros de configuração (eventos, parâmetros, horários, calendários…)…");
                int copied = s.copyConfiguration(template.schema(), t.schema(), CONFIGURATION_TABLES, sampleCompany(t));
                job.step(copied + " cadastro(s) de configuração copiados.");
                if (t.sample()) job.step("Dados de exemplo criados (empresa, departamentos, colaboradores).");
                register(t, template);
            } catch (RuntimeException e) {
                rollBack(s, t);
                throw e;
            }
        }
        if (t.sample()) {
            job.step("Gerando batidas de exemplo e calculando…");
            job.warnings(samplePunches(t));
        }
        job.step("Base \"" + t.label() + "\" pronta no schema " + t.schema() + ".");
    }

    private void register(NewTenant t, TenantsDAO.TenantRow template) {
        tenants.insert(t.id(), t.label(), template.database(), t.schema());
        tenants.reload();
    }

    private void rollBack(TenantProvisioningDAO.Session s, NewTenant t) {
        try {
            s.dropCreatedSchema(t.schema());
        } catch (RuntimeException e) {
            log.warn(
                    "Schema {} not dropped after a failed creation: {}",
                    t.schema(),
                    e.getClass().getSimpleName());
        }
        try {
            tenants.delete(t.id());
        } catch (RuntimeException e) {
            log.warn("Tenant {} row not removed: {}", t.id(), e.getClass().getSimpleName());
        }
        tenants.reload();
    }

    private static TenantProvisioningDAO.SampleCompany sampleCompany(NewTenant t) {
        if (!t.sample()) return null;
        LocalDate today = DateUtils.todayDate();
        return new TenantProvisioningDAO.SampleCompany(
                t.label(), today.withDayOfMonth(1), today.withDayOfMonth(today.lengthOfMonth()), SAMPLE_PEOPLE);
    }

    /* ---------------------------------------------------------------- sample punches */
    /**
     * Last 7 days: punches on each employee's schedule (a few minutes off), with one missing punch, one late arrival
     * (25 min) and one overtime (1h10); then the calculation with the routines the base has. Warnings = employees whose
     * calculation failed (the tenant is still created).
     */
    List<String> samplePunches(NewTenant t) {
        List<LocalDate> days = new ArrayList<>();
        for (int i = SAMPLE_DAYS; i >= 1; i--) days.add(DateUtils.todayDate().minusDays(i));
        List<TenantProvisioningDAO.SamplePunch> punches = new ArrayList<>();
        for (int i = 0; i < SAMPLE_PEOPLE.size(); i++) {
            Map<String, Object> schedule = provisioning.schedule(t.id(), i + 1);
            if (schedule == null) continue;
            String cpf = CpfUtils.digits(SAMPLE_PEOPLE.get(i).cpf());
            for (LocalDateTime at : punchesOf(i, schedule, days))
                punches.add(new TenantProvisioningDAO.SamplePunch(cpf, at));
        }
        provisioning.insertPunches(t.id(), punches);
        return calculate(t, days);
    }

    /** the punches of one sample employee over the days, following the schedule of each weekday */
    static List<LocalDateTime> punchesOf(int person, Map<String, Object> schedule, List<LocalDate> days) {
        List<LocalDateTime> out = new ArrayList<>();
        int worked = 0;
        for (LocalDate day : days) {
            String weekday = WEEKDAY[day.getDayOfWeek().getValue() % 7];
            List<int[]> planned = new ArrayList<>(); // {minute of the day, days to add}
            for (String c : PUNCH_COLUMNS) {
                Object minute = schedule.get("cd_" + weekday + "_" + c);
                if (minute == null) continue;
                Object ref = schedule.get("cd_" + weekday + "_" + c + "_referencia");
                planned.add(new int[] {((Number) minute).intValue(), ref == null ? 0 : ((Number) ref).intValue()});
            }
            if (planned.isEmpty()) continue; // day off in the schedule
            int k = worked++;
            List<int[]> marks = new ArrayList<>();
            for (int j = 0; j < planned.size(); j++)
                marks.add(new int[] {
                    Math.max(0, Math.min(LAST_MINUTE, planned.get(j)[0] + ((person * 3 + k * 2 + j) % 5) - 2)),
                    planned.get(j)[1]
                });
            if (person == 2 && k == 1) marks.get(0)[0] = planned.get(0)[0] + 25; // 25 min late
            if (person == 2 && k == 3 && marks.size() > 1) marks = marks.subList(0, marks.size() - 1); // missing
            if (person == 1 && k == 2)
                marks.get(marks.size() - 1)[0] = Math.min(LAST_MINUTE, planned.get(planned.size() - 1)[0] + 70);
            for (int[] m : marks) out.add(stamp(day, m[0], m[1]));
        }
        return out;
    }

    /** day + minute of the day (+ days to add), seconds zero */
    static LocalDateTime stamp(LocalDate day, int minute, int addDays) {
        return day.plusDays(addDays).atTime(minute / 60, minute % 60);
    }

    private List<String> calculate(NewTenant t, List<LocalDate> days) {
        boolean c010 = provisioning.routineExists(t.id(), t.schema(), "calculo_010");
        boolean c001 = provisioning.routineExists(t.id(), t.schema(), "calculo_001");
        boolean compute = provisioning.routineExists(t.id(), t.schema(), "apontamento_calculo");
        List<String> warnings = new ArrayList<>();
        LocalDate first = days.get(0), last = days.get(days.size() - 1);
        for (int pk = 1; pk <= SAMPLE_PEOPLE.size(); pk++)
            try {
                provisioning.calculate(t.id(), pk, first, last, c010, c001, compute);
            } catch (RuntimeException e) { // one employee that does not calculate does not stop the tenant
                log.warn("Sample employee {} of {} not calculated: {}", pk, t.id(), ExUtils.formatEx(e));
                warnings.add("Colaborador exemplo " + pk + ": o cálculo falhou (detalhe no log do servidor).");
            }
        return warnings;
    }

    /** the trim of the legacy API (JS: also the no-break space) */
    private static String trim(String s) {
        return com.projecterp.ponto.utils.TextUtils.trimSpacesOrEmpty(s);
    }
}
