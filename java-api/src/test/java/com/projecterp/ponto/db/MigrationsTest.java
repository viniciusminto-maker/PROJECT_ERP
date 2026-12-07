package com.projecterp.ponto.db;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/*
 * The Flyway tracks (ml-7): file names Flyway accepts, no repeated version per track, no DDL left in the Java code and the
 * English renames still OFF (docs/contrato/banco.md).
 */
class MigrationsTest {
    private static final Path DB = Path.of("src", "main", "resources", "db");
    private static final Pattern NAME = Pattern.compile("V(\\d+)__[a-z0-9_]+\\.sql");

    @Test
    void namesAndVersions() throws IOException {
        for (String track : List.of("base", "master", "rename/base", "rename/master")) {
            Set<String> versions = new HashSet<>();
            try (Stream<Path> files = Files.list(DB.resolve(track))) {
                for (Path f : files.filter(Files::isRegularFile).toList()) {
                    var m = NAME.matcher(f.getFileName().toString());
                    assertTrue(m.matches(), "migration name: " + f);
                    assertTrue(versions.add(m.group(1)), "repeated version " + m.group(1) + " in " + track);
                }
            }
        }
    }

    /** PE-18: one track per database; base/V1 is the whole Saturno structure (an empty schema starts from it) */
    @Test
    void oneTrackStartingFromTheStructure() throws IOException {
        assertFalse(Files.exists(DB.resolve("structure")), "no second track: the structure is db/base/V1");
        String v1 = Files.readString(DB.resolve("base").resolve("V1__baseline.sql"));
        assertTrue(v1.contains("CREATE TABLE hs_tb_01170"), "V1 creates the Saturno tables");
        assertTrue(v1.contains("calculo_001"), "V1 creates the Saturno routines");
    }

    @Test
    void renamesAreOff() {
        assertFalse(Migrations.ENGLISH_NAMES, "renames only after every module is migrated (banco.md)");
        assertArrayEquals(new String[] {"classpath:db/base"}, Migrations.locations("db/base", "db/rename/base"));
    }

    @Test
    void noRuntimeDdlInJava() throws IOException {
        Pattern ddl = Pattern.compile(
                "CREATE (TABLE|UNIQUE INDEX|INDEX)\\s+IF NOT EXISTS|ADD COLUMN IF NOT EXISTS|CREATE OR REPLACE FUNCTION");
        try (Stream<Path> files = Files.walk(Path.of("src", "main", "java"))) {
            List<Path> offenders = files.filter(f -> f.toString().endsWith(".java"))
                    .filter(f -> {
                        try {
                            return ddl.matcher(Files.readString(f)).find();
                        } catch (IOException e) {
                            throw new IllegalStateException(e);
                        }
                    })
                    .toList();
            assertTrue(offenders.isEmpty(), "DDL goes to a Flyway migration (db/base, db/master): " + offenders);
        }
    }
}
