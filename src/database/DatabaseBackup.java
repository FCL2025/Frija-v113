package database;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import server.ServerProperties;

/**
 * Writes the whole database into {@link #DIRECTORY} with MySQL's own
 * {@code mysqldump}, before {@link DatabaseUpgrade} changes it.
 *
 * <p>The program is looked for where the server says it is installed
 * ({@code @@basedir}), so nothing has to be on {@code PATH} and its version
 * always fits. That only works for a MySQL on this computer.
 *
 * <p>Views are left out: they hold no data, {@link SchemaCheck} creates them
 * again, and a broken one would fail the whole backup.
 */
final class DatabaseBackup {

    private static final System.Logger LOG = System.getLogger(DatabaseBackup.class.getName());

    /** Relative to the working directory, like {@code Logs/}. Nothing in it is ever deleted. */
    static final String DIRECTORY = "backup";

    private static final Pattern HOST = Pattern.compile("//(\\[[^\\]]+\\]|[^/:?,()]+)(?::(\\d+))?/");

    private DatabaseBackup() {
    }

    /** Where the server in a {@code jdbc:mysql://} URL listens. */
    record Address(String host, String port) {
    }

    /**
     * @return the file, or {@code null} if this computer has no {@code mysqldump}
     * for the server, which the caller may accept
     * @throws IOException if the backup was started and failed
     */
    static Path write(final Connection con, final int version) throws IOException, SQLException {
        final String url = ServerProperties.getProperty("tms.Url");
        final String database = DatabaseConnection.databaseName(url);
        final Address address = address(url);
        final Path program = program(con);
        if (database == null || address == null || program == null) {
            return null;
        }
        LOG.log(System.Logger.Level.INFO, "[資料庫] 正在備份資料庫...");

        final Path directory = Files.createDirectories(Path.of(DIRECTORY));
        final String name = database.replaceAll("[^A-Za-z0-9_-]", "_") + "-"
                + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + "-v" + version + ".sql";
        final Path file = directory.resolve(name);
        // Half a backup must not look like one
        final Path partial = directory.resolve(name + ".tmp");

        final List<String> command = new ArrayList<>(List.of(program.toString(), "--no-defaults",
                "--protocol=TCP", "--host=" + address.host(), "--port=" + address.port(),
                "--user=" + ServerProperties.getProperty("tms.User"),
                // These two would need privileges that the account may not have
                "--single-transaction", "--no-tablespaces",
                "--default-character-set=utf8mb4", "--hex-blob", "--result-file=" + partial));
        for (final String view : views(con)) {
            command.add("--ignore-table=" + database + "." + view);
        }
        command.add(database);

        final ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
        // Not on the command line, where every program can read it
        builder.environment().put("MYSQL_PWD", String.valueOf(ServerProperties.getProperty("tms.Pass")));
        final Process process = builder.start();
        process.getOutputStream().close();
        final String output = new String(process.getInputStream().readAllBytes(), Charset.defaultCharset()).strip();
        try {
            if (process.waitFor() != 0) {
                Files.deleteIfExists(partial);
                throw new IOException("mysqldump: " + output);
            }
        } catch (final InterruptedException e) {
            process.destroy();
            Thread.currentThread().interrupt();
            throw new IOException("mysqldump was interrupted", e);
        }
        return Files.move(partial, file, StandardCopyOption.ATOMIC_MOVE);
    }

    /** {@code null} for a URL that names several servers or none. */
    static Address address(final String url) {
        final Matcher m = HOST.matcher(url);
        if (!m.find()) {
            return null;
        }
        final String host = m.group(1).replaceAll("[\\[\\]]", "");
        return new Address(host, m.group(2) == null ? "3306" : m.group(2));
    }

    private static Path program(final Connection con) throws SQLException {
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT @@basedir")) {
            if (rs.next() && rs.getString(1) != null) {
                for (final String name : List.of("mysqldump.exe", "mysqldump")) {
                    final Path path = Path.of(rs.getString(1), "bin", name);
                    if (Files.isRegularFile(path)) {
                        return path.toAbsolutePath();
                    }
                }
            }
        }
        return null;
    }

    private static List<String> views(final Connection con) throws SQLException {
        final List<String> views = new ArrayList<>();
        try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT TABLE_NAME FROM information_schema.VIEWS WHERE TABLE_SCHEMA = DATABASE()")) {
            while (rs.next()) {
                views.add(rs.getString(1));
            }
        }
        return views;
    }
}
