package com.projecterp.ponto.dao.imports;

import com.projecterp.ponto.configuration.ApiProperties;
import com.projecterp.ponto.exceptions.ApiErrorException;
import com.projecterp.ponto.exceptions.BusinessException;
import com.microsoft.sqlserver.jdbc.SQLServerDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;

/*
 * Read-only access to the Saturno database (SQL Server) for the registration import, with the official driver
 * (mssql-jdbc), for the registration import and for a new tenant built from a Saturno (TenantCreationService). It
 * replaces the importacao/saturno.py process ("bancos", "cadastro" and "exportar"), with the same rules:
 *   - always encrypted: a self-signed certificate is accepted only on the same machine (localhost); another machine needs
 *     a valid certificate or the certificate pinned in SATURNO_CERT (encrypt=strict + serverCertificate);
 *   - the server name is checked (server, server\instance or server,port) and every connection value goes through the
 *     driver's setters, never concatenated into a connection string;
 *   - the login must be READ-ONLY (db_datareader): a login that can write or is sysadmin is refused
 *     (SATURNO_ALLOW_WRITE=1, old SATURNO_PERMITIR_ESCRITA, only for local tests);
 *   - Linux: SQL Server user (SATURNO_USER/SATURNO_PASSWORD); without a user, Windows integrated authentication.
 * jOOQ has no SQL Server dialect in the open-source edition, so the few fixed, parameter-free SQL Server queries of the
 * Saturno live only in this class (the tenant base is jOOQ: ImportDAO). Nothing is written on the SQL Server.
 * The rows come as the old JSON did: lower-case column -> value (date-time as "yyyy-mm-dd hh:mm:ss[.ffffff]", date as
 * "yyyy-mm-dd", decimal as BigDecimal, binary as null).
 */
@Repository
@Slf4j
public class SaturnoDAO {
    /** a database with fewer Saturno tables than this is not a Saturno database */
    static final int MIN_SATURNO_TABLES = 50;

    static final int LOGIN_TIMEOUT_SECONDS = 15;

    /** the database list (old 60 s for the whole process) and the registration read (old 10 min) */
    static final int LIST_QUERY_TIMEOUT_SECONDS = 60;

    static final int READ_QUERY_TIMEOUT_SECONDS = 600;

    /** most characters of a SQL Server error shown to the user */
    static final int MAX_ERROR_LENGTH = 300;

    static final Pattern DATABASE = Pattern.compile("^[A-Za-z0-9_\\-]{1,100}$");

    /** server, server\instance, server,port (nothing that changes the connection: ; = { } space) */
    static final Pattern SERVER =
            Pattern.compile("^(tcp:)?[A-Za-z0-9_.\\-]{1,253}(\\\\[A-Za-z0-9_$\\-]{1,128})?(,\\d{1,5})?$");

    static final Pattern USER = Pattern.compile("^[A-Za-z0-9_.\\\\\\-@]{1,128}$");

    static final Set<String> LOCAL_HOSTS = Set.of("localhost", "127.0.0.1", "::1", "(local)", ".");

    private static final String SQL_DATABASES =
            "SELECT name FROM sys.databases WHERE database_id > 4 AND state = 0 ORDER BY name";

    private static final String SQL_SATURNO_SIZE =
            "SELECT (SELECT COUNT(*) FROM sys.tables WHERE name LIKE 'HS[_]TB[_]%'),"
                    + " (SELECT COUNT(*) FROM dbo.HS_TB_01170 WHERE ISNULL(CK_EXCL_01170,0)=0)";

    private static final String SQL_PERMISSIONS = "SELECT IS_SRVROLEMEMBER('sysadmin'),"
            + " HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'INSERT'), HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'UPDATE'),"
            + " HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'DELETE'), HAS_PERMS_BY_NAME(DB_NAME(), 'DATABASE', 'ALTER')";

    /** the registration tables, in the order of the old JSON */
    private static final Map<String, String> REGISTRATION_QUERIES = new LinkedHashMap<>();

    static {
        REGISTRATION_QUERIES.put("companies", "SELECT * FROM dbo.HS_TB_01050 WHERE ISNULL(CK_EXC_TB_01050,0) = 0");
        REGISTRATION_QUERIES.put("departments", "SELECT * FROM dbo.HS_TB_01060 WHERE ISNULL(CK_EXCL_TB_01060,0) = 0");
        REGISTRATION_QUERIES.put("costCenters", "SELECT * FROM dbo.HS_TB_01150 WHERE ISNULL(CK_EXCL_01150,0) = 0");
        REGISTRATION_QUERIES.put("jobs", "SELECT * FROM dbo.HS_TB_01160 WHERE ISNULL(CK_EXCL_01160,0) = 0");
        REGISTRATION_QUERIES.put("schedules", "SELECT * FROM dbo.HS_TB_01140 WHERE ISNULL(CK_EXCLUIDO,0) = 0");
        REGISTRATION_QUERIES.put("employees", "SELECT * FROM dbo.HS_TB_01170 WHERE ISNULL(CK_EXCL_01170,0) = 0");
        REGISTRATION_QUERIES.put(
                "documents",
                "SELECT d.* FROM dbo.HS_TB_01175 d JOIN dbo.HS_TB_01170 p ON p.PK_ID_HS_TB_01170 = d.FK_ID_TB_01170"
                        + " WHERE ISNULL(p.CK_EXCL_01170,0) = 0");
    }

    static final String WRITE_LOGIN = "o login do SQL Server pode gravar";

    private final ApiProperties.Integrations config;

    public SaturnoDAO(ApiProperties properties) {
        this.config = properties.integrations();
    }

    /** the Saturno tables read for the registration import (each row: lower-case column -> value) */
    public record Registration(
            List<Map<String, Object>> companies,
            List<Map<String, Object>> departments,
            List<Map<String, Object>> costCenters,
            List<Map<String, Object>> jobs,
            List<Map<String, Object>> schedules,
            List<Map<String, Object>> employees,
            List<Map<String, Object>> documents) {}

    /** a database with the Saturno tables: name, how many HS_TB tables and active employees */
    public record SaturnoDatabase(String name, int tables, int employees) {}

    /** the databases of the server that have the Saturno tables (old "saturno.py bancos") */
    public List<SaturnoDatabase> databases(String server) {
        List<String> names = new ArrayList<>();
        try (Connection c = connect(server, "master");
                PreparedStatement st = c.prepareStatement(SQL_DATABASES)) {
            st.setQueryTimeout(LIST_QUERY_TIMEOUT_SECONDS);
            try (ResultSet r = st.executeQuery()) {
                while (r.next()) names.add(r.getString(1));
            }
        } catch (SQLException e) {
            throw sqlError(e);
        }
        List<SaturnoDatabase> out = new ArrayList<>();
        for (String name : names) {
            SaturnoDatabase d = saturnoSize(server, name);
            if (d != null && d.tables() >= MIN_SATURNO_TABLES) out.add(d);
        }
        return out;
    }

    /** null when the database cannot be read (not a Saturno base, no access...); a login that can write still fails */
    private SaturnoDatabase saturnoSize(String server, String name) {
        try (Connection c = connect(server, name);
                PreparedStatement st = c.prepareStatement(SQL_SATURNO_SIZE)) {
            st.setQueryTimeout(LIST_QUERY_TIMEOUT_SECONDS);
            try (ResultSet r = st.executeQuery()) {
                return r.next() ? new SaturnoDatabase(name, r.getInt(1), r.getInt(2)) : null;
            }
        } catch (SQLException | ApiErrorException e) {
            if (e instanceof BusinessException b && b.getMessage().startsWith(WRITE_LOGIN)) throw b;
            log.debug("[saturno] {} skipped: {}", name, e.getMessage());
            return null;
        }
    }

    /** the registration tables of a Saturno database (old "saturno.py cadastro") */
    public Registration registration(String server, String database) {
        try (Connection c = connect(server, database)) {
            Map<String, List<Map<String, Object>>> t = new LinkedHashMap<>();
            for (Map.Entry<String, String> q : REGISTRATION_QUERIES.entrySet())
                t.put(q.getKey(), rows(c, q.getValue()));
            return new Registration(
                    t.get("companies"),
                    t.get("departments"),
                    t.get("costCenters"),
                    t.get("jobs"),
                    t.get("schedules"),
                    t.get("employees"),
                    t.get("documents"));
        } catch (SQLException e) {
            throw sqlError(e);
        }
    }

    /* ------------------------------------------------------------------ full export (new tenant from a Saturno) */

    private static final String SQL_TABLE_COLUMNS = "SELECT t.name, c.name FROM sys.tables t"
            + " JOIN sys.columns c ON c.object_id = t.object_id"
            + " WHERE t.is_ms_shipped = 0 AND SCHEMA_NAME(t.schema_id) = 'dbo' ORDER BY t.name, c.column_id";

    /** rows read per batch handed to the target (old fetchmany(20000)) */
    static final int EXPORT_BATCH = 20_000;

    /** a table copied to the target: lower-case name, the columns in the target's order and how many rows */
    public record ExportedTable(String table, List<String> columns, long rows) {}

    /** where the rows of each table go (the new tenant's schema, TenantProvisioningDAO) */
    @FunctionalInterface
    public interface RowsSink {
        void accept(String table, List<String> columns, List<Object[]> rows);
    }

    /**
     * Every table of a Saturno database that the target also has, with only the columns both sides have, in the target's
     * order (old "saturno.py exportar", without the CSV files): the rows go to the sink in batches. The SELECT of each
     * table is built from the SQL Server catalog names (bracket-quoted), never from input.
     */
    public List<ExportedTable> exportTables(
            String server,
            String database,
            Map<String, List<String>> targetColumns,
            java.util.function.Consumer<String> progress,
            RowsSink sink) {
        try (Connection c = connect(server, database)) {
            List<ExportedTable> out = new ArrayList<>();
            for (Map.Entry<String, List<String>> t :
                    commonColumns(c, targetColumns).entrySet()) {
                long n = exportTable(c, t.getKey(), t.getValue(), sink);
                List<String> lower = t.getValue().stream()
                        .map(x -> x.toLowerCase(Locale.ROOT))
                        .toList();
                out.add(new ExportedTable(t.getKey().toLowerCase(Locale.ROOT), lower, n));
                progress.accept(t.getKey() + ": " + n + " linha(s)");
            }
            return out;
        } catch (SQLException e) {
            throw sqlError(e);
        }
    }

    /** source table name -> source column names that the target table also has, in the target's order */
    private static Map<String, List<String>> commonColumns(Connection c, Map<String, List<String>> target)
            throws SQLException {
        Map<String, Map<String, String>> source = new LinkedHashMap<>();
        try (PreparedStatement st = c.prepareStatement(SQL_TABLE_COLUMNS)) {
            st.setQueryTimeout(LIST_QUERY_TIMEOUT_SECONDS);
            try (ResultSet r = st.executeQuery()) {
                while (r.next())
                    source.computeIfAbsent(r.getString(1), k -> new LinkedHashMap<>())
                            .put(r.getString(2).toLowerCase(Locale.ROOT), r.getString(2));
            }
        }
        Map<String, List<String>> out = new LinkedHashMap<>();
        for (Map.Entry<String, Map<String, String>> t : source.entrySet()) {
            List<String> wanted = target.get(t.getKey().toLowerCase(Locale.ROOT));
            if (wanted == null) continue;
            List<String> common = new ArrayList<>();
            for (String col : wanted) {
                String src = t.getValue().get(col.toLowerCase(Locale.ROOT));
                if (src != null) common.add(src);
            }
            if (!common.isEmpty()) out.put(t.getKey(), common);
        }
        return out;
    }

    private static long exportTable(Connection c, String table, List<String> columns, RowsSink sink)
            throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < columns.size(); i++) sql.append(i == 0 ? "" : ", ").append(bracket(columns.get(i)));
        sql.append(" FROM [dbo].").append(bracket(table));
        List<String> lower =
                columns.stream().map(x -> x.toLowerCase(Locale.ROOT)).toList();
        String target = table.toLowerCase(Locale.ROOT);
        long n = 0;
        try (PreparedStatement st = c.prepareStatement(sql.toString())) {
            st.setQueryTimeout(0); // a big table takes as long as it takes (it is only read)
            st.setFetchSize(EXPORT_BATCH);
            try (ResultSet r = st.executeQuery()) {
                boolean[] wallClock = wallClockColumns(r.getMetaData());
                List<Object[]> batch = new ArrayList<>();
                while (r.next()) {
                    Object[] row = new Object[columns.size()];
                    for (int i = 0; i < row.length; i++) row[i] = targetValue(read(r, i + 1, wallClock));
                    batch.add(row);
                    n++;
                    if (batch.size() == EXPORT_BATCH) {
                        sink.accept(target, lower, batch);
                        batch = new ArrayList<>();
                    }
                }
                if (!batch.isEmpty()) sink.accept(target, lower, batch);
            }
        }
        return n;
    }

    /** a catalog name as a SQL Server identifier */
    static String bracket(String name) {
        return "[" + name.replace("]", "]]") + "]";
    }

    /** SQL Server types that hold a wall-clock date-time without zone */
    private static final java.util.Set<String> WALL_CLOCK_TYPES =
            java.util.Set.of("datetime", "datetime2", "smalldatetime");

    /** which columns (1-based index) are wall-clock date-times */
    static boolean[] wallClockColumns(ResultSetMetaData md) throws SQLException {
        boolean[] out = new boolean[md.getColumnCount() + 1];
        for (int i = 1; i < out.length; i++) {
            String type = md.getColumnTypeName(i);
            out[i] = type != null && WALL_CLOCK_TYPES.contains(type.toLowerCase(Locale.ROOT));
        }
        return out;
    }

    /*
     * A column value. A date-time is read as LocalDateTime, built by the driver straight from the stored fields: through
     * java.sql.Timestamp it would pass by the JVM time zone, and a time that does not exist in Sao Paulo (the first hour
     * of the days daylight saving time started, until 2018) would move one hour ahead. The old import (pyodbc) kept the
     * stored text as it was.
     */
    static Object read(ResultSet r, int column, boolean[] wallClock) throws SQLException {
        return wallClock[column] ? r.getObject(column, LocalDateTime.class) : r.getObject(column);
    }

    /** the value as the PostgreSQL target takes it (no NUL in text, java.time for dates) */
    static Object targetValue(Object v) {
        if (v instanceof String s) return s.indexOf('\0') >= 0 ? s.replace("\0", "") : s;
        if (v instanceof Timestamp t) return t.toLocalDateTime();
        if (v instanceof Date d) return d.toLocalDate();
        if (v instanceof Time t) return t.toLocalTime();
        if (v instanceof microsoft.sql.DateTimeOffset o) return o.getOffsetDateTime();
        return v;
    }

    private static List<Map<String, Object>> rows(Connection c, String sql) throws SQLException {
        try (PreparedStatement st = c.prepareStatement(sql)) {
            st.setQueryTimeout(READ_QUERY_TIMEOUT_SECONDS);
            try (ResultSet r = st.executeQuery()) {
                ResultSetMetaData md = r.getMetaData();
                boolean[] wallClock = wallClockColumns(md);
                List<Map<String, Object>> out = new ArrayList<>();
                while (r.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (int i = 1; i <= md.getColumnCount(); i++)
                        row.put(md.getColumnLabel(i).toLowerCase(Locale.ROOT), jsonValue(read(r, i, wallClock)));
                    out.add(row);
                }
                return out;
            }
        }
    }

    /** the value as the old JSON carried it */
    static Object jsonValue(Object v) {
        if (v instanceof Timestamp t) return dateTimeText(t.toLocalDateTime());
        if (v instanceof LocalDateTime t) return dateTimeText(t);
        if (v instanceof Date d) return d.toLocalDate().toString();
        if (v instanceof Time t) return t.toLocalTime().toString();
        if (v instanceof byte[]) return null;
        if (v == null || v instanceof Number || v instanceof Boolean || v instanceof String) return v;
        return v.toString();
    }

    /** "yyyy-mm-dd hh:mm:ss" with ".ffffff" when there are fractions of a second (Python isoformat) */
    static String dateTimeText(LocalDateTime t) {
        String s = t.toLocalDate() + " "
                + String.format(Locale.ROOT, "%02d:%02d:%02d", t.getHour(), t.getMinute(), t.getSecond());
        return t.getNano() == 0 ? s : s + String.format(Locale.ROOT, ".%06d", t.getNano() / 1000);
    }

    /* ------------------------------------------------------------------ connection */

    private Connection connect(String serverAsked, String database) throws SQLException {
        String server = serverAsked == null || serverAsked.isBlank() ? config.saturnoServer() : serverAsked.trim();
        SQLServerDataSource ds = dataSource(server, database);
        Connection c;
        try {
            c = ds.getConnection();
        } catch (SQLException e) {
            String m = String.valueOf(e.getMessage()).toLowerCase(Locale.ROOT);
            if (m.contains("certificate") || m.contains("certificado"))
                throw new BusinessException("o certificado do SQL Server não é confiável: instale um certificado válido"
                        + " ou fixe-o em SATURNO_CERT");
            throw e;
        }
        try {
            requireReadOnly(c);
        } catch (SQLException | RuntimeException e) {
            c.close();
            throw e;
        }
        return c;
    }

    /** the driver configuration: every value through a setter (no connection string is built from input) */
    SQLServerDataSource dataSource(String server, String database) {
        if (!DATABASE.matcher(database).matches()) throw new BusinessException("nome de banco inválido");
        if (!SERVER.matcher(server).matches())
            throw new BusinessException(
                    "Nome de servidor inválido: use servidor, servidor\\instância ou servidor,porta.");
        String user = config.saturnoUser();
        if (!user.isEmpty() && !USER.matcher(user).matches())
            throw new BusinessException("usuário do SQL Server inválido");
        SQLServerDataSource ds = new SQLServerDataSource();
        String host = server.replaceFirst("^tcp:", "");
        int comma = host.indexOf(',');
        if (comma >= 0) {
            ds.setPortNumber(Integer.parseInt(host.substring(comma + 1)));
            host = host.substring(0, comma);
        }
        int slash = host.indexOf('\\');
        if (slash >= 0) {
            ds.setInstanceName(host.substring(slash + 1));
            host = host.substring(0, slash);
        }
        ds.setServerName(host);
        ds.setDatabaseName(database);
        ds.setApplicationIntent("ReadOnly");
        ds.setLoginTimeout(LOGIN_TIMEOUT_SECONDS);
        if (user.isEmpty()) ds.setIntegratedSecurity(true);
        else {
            ds.setUser(user);
            ds.setPassword(config.saturnoPassword());
        }
        tls(ds, host);
        return ds;
    }

    /** encryption: pinned certificate (SATURNO_CERT) > same machine (own certificate accepted) > valid certificate */
    private void tls(SQLServerDataSource ds, String host) {
        String cert = config.saturnoCert();
        if (!cert.isEmpty()) {
            if (!Files.isRegularFile(Path.of(cert)))
                throw new BusinessException("SATURNO_CERT não encontrado: " + cert);
            ds.setEncrypt("strict");
            ds.setServerCertificate(cert);
            return;
        }
        ds.setEncrypt("true");
        ds.setTrustServerCertificate(isLocal(host));
    }

    static boolean isLocal(String host) {
        return LOCAL_HOSTS.contains(host.toLowerCase(Locale.ROOT));
    }

    /** refuses a login that can write in the database or is sysadmin: reading the Saturno never changes it */
    private void requireReadOnly(Connection c) throws SQLException {
        if (config.saturnoAllowWrite()) return;
        try (PreparedStatement st = c.prepareStatement(SQL_PERMISSIONS);
                ResultSet r = st.executeQuery()) {
            r.next();
            boolean canWrite = false;
            for (int i = 1; i <= 5; i++) canWrite |= r.getInt(i) == 1;
            if (canWrite)
                throw new BusinessException(WRITE_LOGIN + " (ou é sysadmin): use um login só de leitura"
                        + " (db_datareader), como o projecterp_migracao criado pelo projecterp-simulacao-sql.sh");
        }
    }

    /** a SQL Server failure as the user saw it before ("SQL Server: <message>"), 502 */
    private static ApiErrorException sqlError(SQLException e) {
        String m = String.valueOf(e.getMessage());
        m = m.substring(m.lastIndexOf("] ") + 1).trim();
        if (m.length() > MAX_ERROR_LENGTH) m = m.substring(0, MAX_ERROR_LENGTH);
        log.warn("[saturno] SQL Server: {}", m);
        return new ApiErrorException(HttpStatus.BAD_GATEWAY, "SQL Server: " + m, "SATURNO_ERROR");
    }
}
