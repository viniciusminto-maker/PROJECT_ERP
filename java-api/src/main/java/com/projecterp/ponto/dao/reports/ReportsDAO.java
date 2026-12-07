package com.projecterp.ponto.dao.reports;

import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01050;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01060;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01100;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01101;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01160;
import static com.projecterp.ponto.jooq.entities.tenant.Tables.HS_TB_01170;
import static org.jooq.impl.DSL.asterisk;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.inline;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.val;

import com.projecterp.ponto.dao.conditions.PersonConditions;
import com.projecterp.ponto.db.TenantDsl;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.jooq.Field;
import org.jooq.QueryPart;
import org.jooq.Record;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.interceptor.TransactionAspectSupport;

/*
 * Reports (time card, closure, occurrences, totals, hour bank) and the payroll export. The report functions of the
 * Saturno (relatorio_*, dt_retorna_banco_horas_sintetico) create temporary tables, so every report runs in a transaction
 * that ALWAYS ends in rollback (rollbackAtEnd), as before. The functions are not generated (DDLDatabase does not read
 * plpgsql): they are called by a minimal jOOQ template "select * from fn(p_x => {0}, ...)" with bound values, built only
 * from the constant names of this class, and their columns become the typed rows below.
 */
@Repository
@RequiredArgsConstructor
public class ReportsDAO {
    /** p_id_usuario of relatorio_001: the Saturno user (the API always sent 1) */
    private static final int SATURNO_USER = 1;

    private static final LocalTime END_OF_DAY = LocalTime.of(23, 59, 59);

    private final TenantDsl tenant;

    /** a named argument of a database function */
    private record Arg(String name, Field<?> value) {}

    public record CompanyRow(Integer id, Integer code, String description, LocalDateTime start, LocalDateTime end) {}

    public record DepartmentRow(Integer id, String code, String description) {}

    public record JobTitleRow(Integer id, Integer code, String description) {}

    public record EmployeeRow(
            Integer id,
            String name,
            Long badge,
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            boolean dismissed) {}

    public record EventRow(Integer id, Integer code, String description, boolean monetary) {}

    /** relatorio_espelho_ponto_retorna_funcionarios: the header of one employee's time card */
    public record TimeCardHeaderRow(
            Integer employeeId,
            String companyName,
            String companyDocument,
            String companyType,
            String cei,
            String address,
            String district,
            String city,
            String state,
            String scheduleKind,
            String scheduleCode,
            String scheduleDescription,
            String category,
            String department,
            String jobTitle,
            String pis,
            String cpf,
            String ctps) {}

    /** relatorio_espelho_ponto_retorna_resumo */
    public record SummaryRow(String code, String description, String type, BigDecimal value) {}

    /** relatorio_espelho_ponto_retorna_justificativas */
    public record JustificationRow(LocalDate date, String code, String description) {}

    /** relatorio_espelho_ponto_retorna_bancohoras */
    public record HourBankRow(BigDecimal previous, BigDecimal credit, BigDecimal debit, BigDecimal balance) {}

    /** relatorio_fechamento: one employee and one event (code null = employee without events) */
    public record ClosureRow(
            String company,
            String cnpj,
            LocalDate periodStart,
            LocalDate periodEnd,
            String department,
            String badge,
            String payrollCode,
            String name,
            String jobTitle,
            String status,
            Integer code,
            String description,
            BigDecimal value,
            String valueType,
            Boolean payroll,
            Boolean summary) {}

    /** relatorio_001 */
    public record OccurrenceRow(
            Integer employeeId,
            String date,
            String weekday,
            String company,
            String department,
            String jobTitle,
            String badge,
            String name,
            String type,
            BigDecimal overtime) {}

    /** relatorio_totalizador_valores */
    public record TotalRow(
            Integer employeeId,
            String company,
            String department,
            String badge,
            String name,
            Integer eventCode,
            String eventDescription,
            BigDecimal value) {}

    /** dt_retorna_banco_horas_sintetico */
    public record BalanceRow(
            Integer employeeId,
            String company,
            String badge,
            String name,
            String department,
            String jobTitle,
            String previous,
            String credit,
            String debit,
            String current) {}

    /** the employees of the report filters */
    public record EmployeeFilter(
            Integer companyId,
            Integer departmentId,
            Integer jobTitleId,
            Collection<Integer> employeeIds,
            boolean includeDismissed,
            Collection<Integer> scope) {}

    /** what relatorio_001 is asked for */
    public record OccurrenceFilter(
            LocalDate start,
            LocalDate end,
            int companyId,
            boolean missingPunch,
            boolean onLeave,
            boolean vacation,
            boolean dismissed,
            boolean absence,
            boolean overtime,
            int minimumOvertime,
            boolean lateness,
            int minimumLateness,
            boolean dayOff,
            boolean rest,
            boolean holiday,
            boolean noWorkday,
            boolean scheduleDivergence) {}

    /** the report ends in rollback: the temporary tables of the report functions never stay */
    public void rollbackAtEnd() {
        TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
    }

    /** runs a step inside a savepoint: a failure rolls back only the step and answers null */
    public <T> T inSavepoint(Supplier<T> step) {
        TransactionStatus tx = TransactionAspectSupport.currentTransactionStatus();
        Object savepoint = tx.createSavepoint();
        try {
            T value = step.get();
            tx.releaseSavepoint(savepoint);
            return value;
        } catch (RuntimeException e) {
            tx.rollbackToSavepoint(savepoint);
            return null;
        }
    }

    /* ---------------- filters of the screen ---------------- */

    public List<CompanyRow> companies(Collection<Integer> scope) {
        var e = HS_TB_01050;
        return tenant.dsl()
                .select(
                        e.PK_ID_TB_01050,
                        e.CD_COD_TB_01050,
                        e.DS_RZ_TB_01050,
                        e.DT_FCH_INI_TB_01050,
                        e.DT_FCH_FIM_TB_0105)
                .from(e)
                .where(coalesce(e.CK_EXC_TB_01050, inline(false)).isFalse())
                .and(scope == null ? noCondition() : e.PK_ID_TB_01050.in(scope))
                .orderBy(e.CD_COD_TB_01050)
                .fetch(r -> new CompanyRow(r.value1(), r.value2(), r.value3(), r.value4(), r.value5()));
    }

    public List<DepartmentRow> departments() {
        var d = HS_TB_01060;
        return tenant.dsl()
                .select(d.PK_ID_TB_01060, d.CD_COD_TB_01060, d.DS_DES_TB_01060)
                .from(d)
                .where(coalesce(d.CK_EXCL_TB_01060, inline(false)).isFalse())
                .orderBy(d.DS_DES_TB_01060)
                .fetch(r -> new DepartmentRow(r.value1(), r.value2(), r.value3()));
    }

    public List<JobTitleRow> jobTitles() {
        var c = HS_TB_01160;
        return tenant.dsl()
                .select(c.PK_ID_01160, c.CD_COD_01160, c.DS_DESC_01160)
                .from(c)
                .where(coalesce(c.CK_EXCL_01160, inline(false)).isFalse())
                .orderBy(c.DS_DESC_01160)
                .fetch(r -> new JobTitleRow(r.value1(), r.value2(), r.value3()));
    }

    public List<EmployeeRow> employees(Collection<Integer> scope) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(
                        p.PK_ID_HS_TB_01170,
                        p.DS_NOME_HS_TB_01170,
                        p.NM_CODCH_HS_TB_01170,
                        p.FK_EMPR_HS_TB_01170,
                        p.FK_DPT_HS_TB_01170,
                        p.FK_CARG_HS_TB_01170,
                        coalesce(p.CK_DESL_01170, inline(false)))
                .from(p)
                .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(PersonConditions.companyScope(p, scope))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(r -> new EmployeeRow(
                        r.value1(),
                        r.value2(),
                        r.value3(),
                        r.value4(),
                        r.value5(),
                        r.value6(),
                        Boolean.TRUE.equals(r.value7())));
    }

    /** the employee ids of the filters (not deleted; dismissed only when asked), by name */
    public List<Integer> filteredEmployees(EmployeeFilter f) {
        var p = HS_TB_01170;
        return tenant.dsl()
                .select(p.PK_ID_HS_TB_01170)
                .from(p)
                .where(coalesce(p.CK_EXCL_01170, inline(false)).isFalse())
                .and(f.companyId() == null ? noCondition() : p.FK_EMPR_HS_TB_01170.eq(f.companyId()))
                .and(f.departmentId() == null ? noCondition() : p.FK_DPT_HS_TB_01170.eq(f.departmentId()))
                .and(f.jobTitleId() == null ? noCondition() : p.FK_CARG_HS_TB_01170.eq(f.jobTitleId()))
                .and(f.employeeIds().isEmpty() ? noCondition() : p.PK_ID_HS_TB_01170.in(f.employeeIds()))
                .and(
                        f.includeDismissed()
                                ? noCondition()
                                : coalesce(p.CK_DESL_01170, inline(false)).isFalse())
                .and(PersonConditions.companyScope(p, f.scope()))
                .orderBy(p.DS_NOME_HS_TB_01170)
                .fetch(p.PK_ID_HS_TB_01170);
    }

    /* ---------------- time card ---------------- */

    public List<TimeCardHeaderRow> timeCardHeaders(String employeesXml) {
        return function(
                        "relatorio_espelho_ponto_retorna_funcionarios",
                        new Arg("p_xml_funcionarios", xml(employeesXml)),
                        new Arg("p_ordenacao", inline(1)))
                .stream()
                .map(r -> new TimeCardHeaderRow(
                        integer(r, "funcionario_id"),
                        text(r, "empresa_razao"),
                        text(r, "empresa_cpf_cnpj"),
                        text(r, "empresa_tipo"),
                        text(r, "empresa_cei_inscricao"),
                        text(r, "empresa_endereco"),
                        text(r, "empresa_bairro"),
                        text(r, "empresa_cidade"),
                        text(r, "empresa_uf"),
                        text(r, "funcionario_horario_escala"),
                        text(r, "funcionario_horario_escala_codigo"),
                        text(r, "funcionario_horario_escala_descricao"),
                        text(r, "funcionario_categoria"),
                        text(r, "departamento_descricao"),
                        text(r, "cargo_descricao"),
                        text(r, "funcionario_pis"),
                        text(r, "funcionario_cpf"),
                        text(r, "funcionario_ctps")))
                .toList();
    }

    public List<SummaryRow> timeCardSummary(LocalDate start, LocalDate end, int employeeId) {
        return function(
                        "relatorio_espelho_ponto_retorna_resumo",
                        new Arg("p_data_inicio", val(start.atStartOfDay())),
                        new Arg("p_data_final", val(end.atStartOfDay())),
                        new Arg("p_funcionario", val(employeeId)),
                        new Arg("p_funcionario_situacao", inline("A")))
                .stream()
                .map(r -> new SummaryRow(
                        text(r, "resumo_codigo"),
                        text(r, "resumo_descricao"),
                        text(r, "resumo_tipo"),
                        decimal(r, "resumo_valor")))
                .toList();
    }

    public List<JustificationRow> timeCardJustifications(LocalDate start, LocalDate end, int employeeId) {
        return function(
                        "relatorio_espelho_ponto_retorna_justificativas",
                        new Arg("p_data_inicio", val(start.atStartOfDay())),
                        new Arg("p_data_final", val(end.atTime(END_OF_DAY))),
                        new Arg("p_funcionario", val(employeeId)))
                .stream()
                .map(r -> new JustificationRow(
                        date(r, "data"), text(r, "justificativa_codigo"), text(r, "justificativa_descricao")))
                .toList();
    }

    /** the hour bank of the time card (null when the function returns no row) */
    public HourBankRow timeCardHourBank(LocalDate start, LocalDate end, int employeeId) {
        List<Record> l = function(
                "relatorio_espelho_ponto_retorna_bancohoras",
                new Arg("p_pesonalizacao_bancodehoras", inline("A")),
                new Arg("p_data_inicio", val(start.atStartOfDay())),
                new Arg("p_data_final", val(end.atTime(END_OF_DAY))),
                new Arg("p_funcionario", val(employeeId)),
                new Arg("p_id_usuario", DSL.castNull(SQLDataType.INTEGER)));
        if (l.isEmpty()) return null;
        Record r = l.getFirst();
        return new HourBankRow(
                decimal(r, "saldo_anterior"), decimal(r, "credito"), decimal(r, "debito"), decimal(r, "saldo"));
    }

    /* ---------------- closure, payroll ---------------- */

    public List<ClosureRow> closure(
            LocalDate reference, boolean summaryOnly, boolean payrollOnly, String employeesXml) {
        return function(
                        "relatorio_fechamento",
                        new Arg("p_periodo", val(reference.atStartOfDay())),
                        new Arg("p_resumo", val(summaryOnly)),
                        new Arg("p_folha", val(payrollOnly)),
                        new Arg("p_xml_funcionarios", xml(employeesXml)))
                .stream()
                .map(r -> new ClosureRow(
                        text(r, "empresa_descricao"),
                        text(r, "empresa_cnpjcpf"),
                        date(r, "empresa_periodo_inicial"),
                        date(r, "empresa_periodo_final"),
                        text(r, "departamento_descricao"),
                        text(r, "cracha"),
                        text(r, "folha"),
                        text(r, "nome"),
                        text(r, "cargo_descricao"),
                        text(r, "situacao"),
                        integer(r, "codigo"),
                        text(r, "descricao"),
                        decimal(r, "valor"),
                        text(r, "tipo_valor"),
                        flag(r, "folha1"),
                        flag(r, "resumo")))
                .toList();
    }

    /** summary events marked "goes to the payroll" (not deleted) */
    public int payrollEventCount() {
        var e = HS_TB_01101;
        return tenant.dsl()
                .fetchCount(
                        e, coalesce(e.CK_EXCL_TB_01101, inline(false)).isFalse().and(e.CK_FOLH_TB_01101.isTrue()));
    }

    /* ---------------- occurrences ---------------- */

    public List<OccurrenceRow> occurrences(OccurrenceFilter f) {
        return function(
                        "relatorio_001",
                        new Arg("p_data_inicial", val(f.start().atStartOfDay())),
                        new Arg("p_data_final", val(f.end().atTime(END_OF_DAY))),
                        new Arg("p_id_empresa", val(f.companyId())),
                        new Arg("p_fm", val(f.missingPunch())),
                        new Arg("p_afastado", val(f.onLeave())),
                        new Arg("p_ferias", val(f.vacation())),
                        new Arg("p_desligado", val(f.dismissed())),
                        new Arg("p_falta", val(f.absence())),
                        new Arg("p_hora_extra", val(f.overtime())),
                        new Arg("p_valor_hora_extra", val(f.minimumOvertime())),
                        new Arg("p_hora_atraso", val(f.lateness())),
                        new Arg("p_valor_hora_atraso", val(f.minimumLateness())),
                        new Arg("p_folga", val(f.dayOff())),
                        new Arg("p_descanco", val(f.rest())),
                        new Arg("p_feriado", val(f.holiday())),
                        new Arg("p_sem_jornada", val(f.noWorkday())),
                        new Arg("p_diverg_horario", val(f.scheduleDivergence())),
                        new Arg("p_id_usuario", inline(SATURNO_USER)))
                .stream()
                .map(r -> new OccurrenceRow(
                        integer(r, "id_func"),
                        text(r, "data"),
                        text(r, "semana"),
                        text(r, "razao"),
                        text(r, "departamento"),
                        text(r, "cargo"),
                        text(r, "cracha"),
                        text(r, "nome"),
                        text(r, "tipo"),
                        decimal(r, "horaextra")))
                .toList();
    }

    /* ---------------- totals ---------------- */

    public List<TotalRow> totals(LocalDate start, LocalDate end, String xml) {
        return function(
                        "relatorio_totalizador_valores",
                        new Arg("p_data_inicial", val(start.atStartOfDay())),
                        new Arg("p_data_final", val(end.atTime(END_OF_DAY))),
                        new Arg("p_xml", xml(xml)))
                .stream()
                .map(r -> new TotalRow(
                        integer(r, "funcionario_id"),
                        text(r, "empresa_nome"),
                        text(r, "departamento_descricao"),
                        text(r, "funcionario_cracha"),
                        text(r, "funcionario_nome"),
                        integer(r, "evento_codigo"),
                        text(r, "evento_descricao"),
                        decimal(r, "evento_valor")))
                .toList();
    }

    public List<EventRow> events(Collection<Integer> ids) {
        var e = HS_TB_01100;
        return tenant.dsl()
                .select(e.PK_ID_01100, e.CD_COD_01100, e.DS_DESC_01100, coalesce(e.CK_VERBA_MONETARIA, inline(false)))
                .from(e)
                .where(e.PK_ID_01100.in(ids))
                .fetch(r -> new EventRow(r.value1(), r.value2(), r.value3(), Boolean.TRUE.equals(r.value4())));
    }

    /* ---------------- hour bank ---------------- */

    public List<BalanceRow> hourBank(LocalDate start, LocalDate end, int companyId) {
        return function(
                        "dt_retorna_banco_horas_sintetico",
                        new Arg("p_data_inicial", val(start.atStartOfDay())),
                        new Arg("p_data_final", val(end.atStartOfDay())),
                        new Arg("p_empresa", val(companyId)),
                        new Arg("p_id_funcionario", inline(0)))
                .stream()
                .map(r -> new BalanceRow(
                        integer(r, "id_funcionario"),
                        text(r, "empresa"),
                        text(r, "matricula"),
                        text(r, "nome"),
                        text(r, "departamento"),
                        text(r, "cargo"),
                        text(r, "saldo_anterior"),
                        text(r, "credito"),
                        text(r, "debito"),
                        text(r, "saldo_atual")))
                .toList();
    }

    /* ------------------------------------------------------------------ helpers */

    private static Field<?> xml(String text) {
        return val(text).cast(SQLDataType.XML);
    }

    /** select * from fn(p_a => {0}, p_b => {1}, ...): the names are the constants of this class */
    private List<Record> function(String fn, Arg... args) {
        StringBuilder template = new StringBuilder(fn).append('(');
        List<QueryPart> values = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (i > 0) template.append(", ");
            template.append(args[i].name()).append(" => {").append(i).append('}');
            values.add(args[i].value());
        }
        template.append(')');
        return tenant.dsl()
                .select(asterisk())
                .from(DSL.table(template.toString(), values.toArray(QueryPart[]::new)))
                .fetch();
    }

    private static Object value(Record r, String column) {
        return r.field(column) == null ? null : r.get(column);
    }

    /** a column of a function row as text (null stays null) */
    private static String text(Record r, String column) {
        Object v = value(r, column);
        return v == null ? null : v.toString();
    }

    private static Integer integer(Record r, String column) {
        Object v = value(r, column);
        if (v instanceof Number n) return n.intValue();
        if (v instanceof String s && s.strip().matches("-?\\d+")) return Integer.valueOf(s.strip());
        return null;
    }

    private static BigDecimal decimal(Record r, String column) {
        Object v = value(r, column);
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        if (v instanceof String s)
            try {
                return new BigDecimal(s.strip());
            } catch (NumberFormatException e) {
                return null;
            }
        return null;
    }

    private static LocalDate date(Record r, String column) {
        Object v = value(r, column);
        if (v instanceof LocalDateTime d) return d.toLocalDate();
        if (v instanceof LocalDate d) return d;
        if (v instanceof OffsetDateTime d) return d.toLocalDate();
        if (v instanceof String s && s.length() >= 10 && s.substring(0, 10).matches("\\d{4}-\\d{2}-\\d{2}"))
            return LocalDate.parse(s.substring(0, 10));
        return null;
    }

    /** a flag column as true/false (boolean, number or a non-empty text); null stays null */
    private static Boolean flag(Record r, String column) {
        Object v = value(r, column);
        if (v == null) return null;
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.doubleValue() != 0;
        return !v.toString().isEmpty();
    }
}
