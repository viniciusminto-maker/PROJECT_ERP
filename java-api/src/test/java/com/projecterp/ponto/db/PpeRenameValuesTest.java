package com.projecterp.ponto.db;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.projecterp.ponto.enums.PpeMovementStatus;
import com.projecterp.ponto.enums.PpeMovementType;
import com.projecterp.ponto.enums.PpeStockTransactionType;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/*
 * Every PPE value the code writes today (enum dbValue) has its English counterpart (the enum name) in the rename
 * migration db/rename/base/V100, so switching the rename on leaves no stored value without a match.
 */
class PpeRenameValuesTest {
    private static final Path V100 =
            Path.of("src", "main", "resources", "db", "rename", "base", "V100__english_names.sql");

    private static void assertMapped(String sql, String table, String column, String from, String to) {
        String line = "UPDATE " + table + " SET " + column + " = '" + to + "' WHERE " + column + " = '" + from + "';";
        assertTrue(sql.contains(line), "missing in V100: " + line);
    }

    @Test
    void everyWrittenValueHasItsEnglishName() throws Exception {
        String sql = Files.readString(V100);
        for (PpeMovementType t : PpeMovementType.values())
            assertMapped(sql, "ppe_movements_api", "type", t.dbValue(), t.name());
        for (PpeMovementStatus s : PpeMovementStatus.values())
            assertMapped(sql, "ppe_movements_api", "status", s.dbValue(), s.name());
        for (PpeStockTransactionType t : PpeStockTransactionType.values())
            assertMapped(sql, "ppe_stock_transactions_api", "type", t.dbValue(), t.name());
    }
}
