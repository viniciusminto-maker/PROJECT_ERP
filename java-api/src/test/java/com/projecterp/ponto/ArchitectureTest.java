package com.projecterp.ponto;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/*
 * Arquitetura em camadas no padrão do PROJECT_ERP (hub-api): Controller -> Service -> DAO -> banco (docs/ESTRUTURA_DE_CODIGO.md).
 * O build quebra se:
 *   - model depender de algo que não seja Java puro;
 *   - dao depender de controllers ou do HTTP;
 *   - os services que já estão limpos (solicitações, abertura do dia) passarem a usar
 *     banco, HTTP ou controllers;
 *   - qualquer classe fora de dao/ e db/ ganhar acesso NOVO ao banco (contagem por classe em arquitetura-legado.properties,
 *     que só pode cair: o SQL que ainda está em controllers e services vai sendo levado para os DAOs).
 */
class ArchitectureTest {
    private static final String BASE_PKG = "com.projecterp.ponto";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages(BASE_PKG);
    }

    /* ---------------- ml-7: the new pattern (ADR-004) for the migrated modules ---------------- */

    /** packages already in the new pattern; a module migrated in stage 2 is added here */
    private static final String[] MIGRATED_SERVICES = {
        BASE_PKG + ".services.calendars..",
        BASE_PKG + ".services.auth..",
        // persons and registrations
        BASE_PKG + ".services.scope..",
        BASE_PKG + ".services.persons..",
        // persons extra and general maintenance
        BASE_PKG + ".services.personsextra..",
        BASE_PKG + ".services.maintenance..",
        BASE_PKG + ".services.documents..",
        BASE_PKG + ".services.locations..",
        BASE_PKG + ".services.messages..",
        BASE_PKG + ".services.events..",
        BASE_PKG + ".services.classhours..",
        BASE_PKG + ".services.registrations..",
        // point and workday
        BASE_PKG + ".services.clocking..",
        BASE_PKG + ".services.fiscal..",
        BASE_PKG + ".services.timesheet..",
        BASE_PKG + ".services.solicitations..",
        BASE_PKG + ".services.closure..",
        BASE_PKG + ".services.calculation..",
        BASE_PKG + ".services.pointmirror..",
        BASE_PKG + ".services.routines..",
        BASE_PKG + ".services.reports..",
        BASE_PKG + ".services.imports..",
        // ACCESS
        BASE_PKG + ".services.users..",
        BASE_PKG + ".services.tenants..",
        BASE_PKG + ".services.credential..",
        BASE_PKG + ".services.peoplemanager..",
        BASE_PKG + ".services.dashboard..",
        BASE_PKG + ".services.health..",
        // PPE and NR-1
        BASE_PKG + ".services.ppe..",
        BASE_PKG + ".services.nr1..",
        // settings and the Maya (the last group of the legacy router)
        BASE_PKG + ".services.log..",
        BASE_PKG + ".services.spreadsheets..",
        BASE_PKG + ".services.ai..",
    };

    /** migrated classes listed one by one (services.face: FaceService; the legacy LegacyFaceService left with PPE) */
    private static final String MIGRATED_SERVICE_CLASSES =
            "br[.]com[.]acme[.]projecterp[.]services[.]face[.]FaceService([$].*)?";

    private static final String[] MIGRATED_DAOS = {
        BASE_PKG + ".dao.calendars..",
        BASE_PKG + ".dao.conditions..",
        // persons and registrations
        BASE_PKG + ".dao.scope..",
        BASE_PKG + ".dao.persons..",
        // persons extra and general maintenance
        BASE_PKG + ".dao.personsextra..",
        BASE_PKG + ".dao.maintenance..",
        BASE_PKG + ".dao.documents..",
        BASE_PKG + ".dao.locations..",
        BASE_PKG + ".dao.messages..",
        BASE_PKG + ".dao.events..",
        BASE_PKG + ".dao.classhours..",
        BASE_PKG + ".dao.registrations..",
        // point and workday
        BASE_PKG + ".dao.clocking..",
        BASE_PKG + ".dao.fiscal..",
        BASE_PKG + ".dao.timesheet..",
        BASE_PKG + ".dao.solicitations..",
        BASE_PKG + ".dao.closure..",
        BASE_PKG + ".dao.routines..",
        BASE_PKG + ".dao.reports..",
        BASE_PKG + ".dao.imports..",
        // ACCESS
        BASE_PKG + ".dao.auth..",
        BASE_PKG + ".dao.users..",
        BASE_PKG + ".dao.tenants..",
        BASE_PKG + ".dao.credential..",
        BASE_PKG + ".dao.peoplemanager..",
        BASE_PKG + ".dao.dashboard..",
        BASE_PKG + ".dao.security..",
        // PPE and NR-1
        BASE_PKG + ".dao.ppe..",
        BASE_PKG + ".dao.nr1..",
        // settings and the Maya
        BASE_PKG + ".dao.ai..",
    };

    private static final String[] MIGRATED_DAO_CLASSES = {
        BASE_PKG + ".dao.log.AuditDAO", BASE_PKG + ".dao.auth.LoginAttemptsDAO", BASE_PKG + ".dao.log.ChangeLogDAO",
    };

    /* migrated DAOs in packages that still have legacy ones (dao.face: LegacyFaceDAO) */
    private static final String MIGRATED_DAO_CLASS_NAMES = "br[.]com[.]acme[.]projecterp[.]dao[.]"
            + "(face[.]FaceDAO|calculation[.]CalculationRoutinesDAO|calculation[.]TimeCalculationDAO)([$].*)?";

    @Test
    void restControllersOnlyCallServices() {
        classes()
                .that()
                .areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PKG + ".services..",
                        BASE_PKG + ".dtos..",
                        BASE_PKG + ".security..",
                        BASE_PKG + ".utils..",
                        BASE_PKG + ".exceptions..",
                        BASE_PKG + ".controllers..",
                        BASE_PKG + ".enums..", // PPE/NR-1: enum query parameters and DTO fields
                        "java..",
                        "jakarta.validation..",
                        "org.springframework..",
                        "io.swagger..",
                        "lombok..",
                        "org.apache.logging..")
                .because("a controller only reads the request, calls the service and returns a DTO")
                .check(classes);
    }

    @Test
    void restControllersSecureEveryEndpoint() {
        com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods()
                .that()
                .areDeclaredInClassesThat()
                .areAnnotatedWith(org.springframework.web.bind.annotation.RestController.class)
                .and()
                .areMetaAnnotatedWith(org.springframework.web.bind.annotation.RequestMapping.class)
                .should()
                .beAnnotatedWith(org.springframework.security.access.annotation.Secured.class)
                .because("every endpoint declares its roles (utils/Roles)")
                .check(classes);
    }

    @Test
    void migratedServicesHaveNoHttp() {
        noClasses()
                .that()
                .resideInAnyPackage(MIGRATED_SERVICES)
                .or()
                .haveNameMatching(MIGRATED_SERVICE_CLASSES)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PKG + ".controllers..",
                        BASE_PKG + ".components.http..",
                        BASE_PKG + ".db..",
                        "jakarta.servlet..",
                        "org.springframework.web..",
                        "org.springframework.http..",
                        "javax.sql..",
                        "java.sql..")
                .because("the service has the rules; HTTP is the controller's, the database the DAO's")
                .check(classes);
    }

    @Test
    void migratedDaosUseOnlyJooq() {
        noClasses()
                .that()
                .resideInAnyPackage(MIGRATED_DAOS)
                .or()
                .haveFullyQualifiedName(MIGRATED_DAO_CLASSES[0])
                .or()
                .haveFullyQualifiedName(MIGRATED_DAO_CLASSES[1])
                .or()
                .haveFullyQualifiedName(MIGRATED_DAO_CLASSES[2])
                .or()
                .haveNameMatching(MIGRATED_DAO_CLASS_NAMES)
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PKG + ".controllers..",
                        BASE_PKG + ".services..",
                        BASE_PKG + ".components.http..",
                        "jakarta.servlet..",
                        "org.springframework.web..")
                .because("the DAO only talks to the database, through jOOQ (no SQL in strings)")
                .check(classes);
    }

    @Test
    void modelIsPureJava() {
        classes()
                .that()
                .resideInAPackage(BASE_PKG + ".model..")
                .should()
                .onlyDependOnClassesThat()
                .resideInAnyPackage(BASE_PKG + ".model..", "java..")
                .because("regra de negócio não depende de HTTP, banco ou framework")
                .check(classes);
    }

    @Test
    void daoDoesNotKnowControllersOrHttp() {
        noClasses()
                .that()
                .resideInAPackage(BASE_PKG + ".dao..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(BASE_PKG + ".controllers..", BASE_PKG + ".components.http..")
                .because("o DAO só acessa o banco")
                .check(classes);
    }

    @Test
    void cleanServicesHaveNoInfrastructure() {
        noClasses()
                .that()
                .resideInAnyPackage(BASE_PKG + ".services.dayopening..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        BASE_PKG + ".db..",
                        BASE_PKG + ".components.http..",
                        BASE_PKG + ".controllers..",
                        "javax.sql..",
                        "java.sql..")
                .because("o service fala com o banco pelo DAO (jOOQ), nunca por DataSource ou JDBC")
                .check(classes);
    }

    /*
     * Acesso a banco fora de dao/ e db/: conta, por classe, as dependências diretas de com.projecterp.ponto.db.* e java.sql.*.
     * Nenhuma classe pode subir e nenhuma classe nova pode ter. A base (src/test/resources/arquitetura-legado.properties) só
     * muda de propósito: ARQ_GERAR_BASE=1 gradlew test, em commit revisado.
     */
    private static final Path BASELINE = Path.of("src", "test", "resources", "arquitetura-legado.properties");

    private static final java.util.Set<String> WIRING = java.util.Set.of(
            "TenantDatabases", "TenantDsl", "MasterDsl", "TenantRoutingDataSource", "MasterDataSource", "Migrations");

    static TreeMap<String, Integer> databaseAccessOutsideDao() {
        TreeMap<String, Integer> counts = new TreeMap<>();
        for (JavaClass c : classes) {
            String pkg = c.getPackageName();
            if (pkg.startsWith(BASE_PKG + ".dao")
                    || pkg.startsWith(BASE_PKG + ".db")
                    || pkg.startsWith(BASE_PKG + ".tools")
                    || pkg.startsWith(BASE_PKG + ".exceptions")) continue; // ExUtils only reads SQLState for the log
            String owner =
                    c.getName().replaceAll("\\$.*$", ""); // classes internas e lambdas contam para a classe de fora
            long n = c.getDirectDependenciesFromSelf().stream()
                    .filter(d -> {
                        String p = d.getTargetClass().getPackageName();
                        // ml-7: the Spring wiring of the pools (TenantDatabases, TenantDsl, data sources) is not SQL
                        // access
                        String owner0 = d.getTargetClass().getName().replaceAll("\\$.*$", "");
                        if (WIRING.contains(owner0.substring(owner0.lastIndexOf('.') + 1))) return false;
                        return p.equals(BASE_PKG + ".db") || p.startsWith("java.sql");
                    })
                    .count();
            if (n > 0) counts.merge(owner, (int) n, Integer::sum);
        }
        return counts;
    }

    @Test
    void noNewDatabaseAccessOutsideDao() throws Exception {
        TreeMap<String, Integer> current = databaseAccessOutsideDao();
        if ("1".equals(System.getenv("ARQ_GERAR_BASE"))) {
            StringBuilder sb = new StringBuilder(
                    "# acessos a banco (db.*, java.sql) por classe fora de dao/ e db/; só pode cair. Gerado por ARQ_GERAR_BASE=1 gradlew test\n");
            current.forEach((k, v) -> sb.append(k).append('=').append(v).append('\n'));
            Files.writeString(BASELINE, sb.toString());
            return;
        }
        assertTrue(
                Files.exists(BASELINE),
                "falta a base " + BASELINE + " (gerar com ARQ_GERAR_BASE=1 em commit revisado)");
        Properties baseline = new Properties();
        try (var in = Files.newBufferedReader(BASELINE)) {
            baseline.load(in);
        }
        List<String> worse = new ArrayList<>();
        current.forEach((k, v) -> {
            int b = Integer.parseInt(baseline.getProperty(k, "0"));
            if (v > b) worse.add(k + ": " + b + " -> " + v);
        });
        assertTrue(
                worse.isEmpty(),
                "SQL novo vai para um DAO; fora de dao/ o acesso ao banco só diminui. Subiu: " + worse);
    }
}
