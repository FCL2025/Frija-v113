package database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
    @DisplayName("the address for mysqldump comes from tms.Url")
    void address() {
        assertEquals(new DatabaseBackup.Address("localhost", "3307"),
                DatabaseBackup.address("jdbc:mysql://localhost:3307/twmsv113?autoReconnect=true"));
        assertEquals(new DatabaseBackup.Address("127.0.0.1", "3306"), DatabaseBackup.address("jdbc:mysql://127.0.0.1/twmsv113"));
        assertEquals(new DatabaseBackup.Address("::1", "3306"), DatabaseBackup.address("jdbc:mysql://[::1]:3306/twmsv113"));
        assertNull(DatabaseBackup.address("jdbc:mysql://a:1,b:2/twmsv113"));
    }
}
