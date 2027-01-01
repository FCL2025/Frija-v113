package database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** What can be checked without a database. The steps themselves are checked by starting the server against an old one. */
class DatabaseUpgradeTest {

    @Test
    @DisplayName("the steps are numbered 1, 2, 3 ... without a gap")
    void numbers() {
        for (int i = 0; i < DatabaseUpgrade.STEPS.size(); i++) {
            assertEquals(i + 1, DatabaseUpgrade.STEPS.get(i).version());
        }
    }

    @Test
    @DisplayName("sql/twmsv113.sql creates schema_version first and with the version of the last step")
    void fileIsUpToDate() throws IOException {
        final SchemaCheck.Schema schema = SchemaCheck.parse(Files.readString(Path.of(SchemaCheck.SCHEMA_FILE)));
        // First: an interrupted first start must not leave a database that looks like an old one
        final SchemaCheck.Table table = schema.tables.values().iterator().next();
        assertEquals(DatabaseUpgrade.TABLE, table.name);
        assertEquals(1, table.statements.size());
        assertTrue(table.statements.getFirst().contains("VALUES (" + DatabaseUpgrade.LATEST + ","),
                table.statements.getFirst());
    }

    @Test
    @DisplayName("each second job exam monster has its required drops in the dump and in upgrade 8")
    void secondJobDrops() throws Exception {
        // Monster IDs from the life entries of the 108000xxx exam maps, in room order.
        final List<String> expected = List.of(
                "9000200, 4031013, 1, 1, 0, 300000",
                "9000201, 4031013, 1, 1, 0, 300000",
                "9000001, 4031013, 1, 1, 0, 300000",
                "9000002, 4031013, 1, 1, 0, 300000",
                "9000100, 4031013, 1, 1, 0, 300000",
                "9000101, 4031013, 1, 1, 0, 300000",
                "9000300, 4031013, 1, 1, 0, 300000",
                "9000301, 4031013, 1, 1, 0, 300000",
                "9001005, 4031857, 1, 1, 0, 999999",
                "9001006, 4031856, 1, 1, 0, 999999",
                "9001011, 4032096, 1, 1, 20201, 700000",
                "9001011, 4032097, 1, 1, 20202, 700000",
                "9001011, 4032098, 1, 1, 20203, 700000",
                "9001011, 4032099, 1, 1, 20204, 700000",
                "9001011, 4032100, 1, 1, 20205, 700000",
                "9001012, 4032311, 1, 1, 21202, 999999");

        final SchemaCheck.Schema schema = SchemaCheck.parse(Files.readString(Path.of(SchemaCheck.SCHEMA_FILE)));
        final String dump = String.join("\n", schema.tables.get("drop_data").statements);
        final List<String> inserts = new ArrayList<>();
        final Statement statement = (Statement) Proxy.newProxyInstance(Statement.class.getClassLoader(),
                new Class<?>[]{Statement.class}, (proxy, method, args) -> {
                    assertEquals("execute", method.getName());
                    inserts.add((String) args[0]);
                    return false;
                });
        DatabaseUpgrade.STEPS.get(7).action().run(statement);
        assertEquals(expected.size(), inserts.size());
        for (final String row : expected) {
            final String[] fields = row.split(", ");
            final String pair = fields[0] + ", " + fields[1];
            final var matches = Pattern.compile("\\(\\d+, " + pair + ", [^)]*\\)").matcher(dump);
            assertEquals(1, matches.results().count(), pair);
            assertTrue(dump.contains(", " + row + ")"), row);
            final String guardedInsert = "SELECT " + row + " FROM DUAL WHERE NOT EXISTS "
                    + "(SELECT 1 FROM drop_data WHERE dropperid = " + fields[0] + " AND itemid = " + fields[1] + ")";
            assertTrue(inserts.stream().anyMatch(sql -> sql.endsWith(guardedInsert)), row);
        }
    }

    @Test
    @DisplayName("the address for mysqldump comes from tms.Url")
    void address() {
        assertEquals(new DatabaseBackup.Address("localhost", "3307"),
                DatabaseBackup.address("jdbc:mysql://localhost:3307/twmsv113?autoReconnect=true"));
        assertEquals(new DatabaseBackup.Address("127.0.0.1", "3306"), DatabaseBackup.address("jdbc:mysql://127.0.0.1/twmsv113"));
        assertEquals(new DatabaseBackup.Address("::1", "3306"), DatabaseBackup.address("jdbc:mysql://[::1]:3306/twmsv113"));
        assertNull(DatabaseBackup.address("jdbc:mysql://a:1,b:2/twmsv113"));
    }
}
