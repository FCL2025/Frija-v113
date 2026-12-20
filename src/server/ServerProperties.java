package server;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import database.DatabaseConnection;
import database.SchemaCheck;
import java.io.FileInputStream;
import java.io.InputStreamReader;

/**
 *
 * @author Emilyx3
 */
public class ServerProperties {

    // Declared before the static block below, which uses it: static fields and
    // static initialisers run in the order they are written.
    private static final System.Logger LOG = System.getLogger(ServerProperties.class.getName());

    private static final Properties props = new Properties();

    private static final String[] toLoad = {
        "Settings.ini"
    };

    /**
     * System property that {@code Launcher.bat test} sets. Any test that uses a
     * class which reads a setting gets here, and would otherwise create, upgrade
     * or wait for the database of the server that {@code Settings.ini} names.
     */
    private static final String NO_DATABASE = "tms.noDatabase";

    private ServerProperties() {
    }

    static {
        for (String s : toLoad) {
            InputStreamReader fr;
            try {
                fr = new InputStreamReader(new FileInputStream(s), "UTF-8");
                props.load(fr);
                fr.close();
            } catch (IOException ex) {
                // ERROR: this file is not read, so every tms.* key in it is
                // missing and the server runs on defaults it never announced.
                LOG.log(System.Logger.Level.ERROR, "Error reading " + s, ex);
            }
        }
        if (!Boolean.getBoolean(NO_DATABASE)) {
            readDatabase();
        }
    }

    /** Creates or upgrades the database and reads the ports of the channels from it. Ends the server if it can't. */
    private static void readDatabase() {
        // Before the query below, which exits when the table is missing - and
        // auth_server_channel_ip is one of the tables this can create. Needs
        // tms.Url / tms.User / tms.Pass, hence after the file is read.
        try {
            SchemaCheck.ensure();
        } catch (RuntimeException ex) {
            // The database is too new or half upgraded. Running on it could
            // damage what the players have.
            LOG.log(System.Logger.Level.ERROR, "[資料庫] 伺服器無法啟動。" + ex.getMessage(), ex.getCause());
            System.exit(1);
        }
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM auth_server_channel_ip");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                props.put(rs.getString("name") + rs.getInt("channelid"), rs.getString("value"));
            }
        } catch (SQLException ex) {
            // ERROR: the line before System.exit(0), and for most startup
            // failures the only thing printed at all.
            LOG.log(System.Logger.Level.ERROR, "Error reading auth_server_channel_ip", ex);
            System.exit(0); //Big ass error.
        }
    }

    public static String getProperty(String s) {
        return props.getProperty(s);
    }

    public static void setProperty(String prop, String newInf) {
        props.setProperty(prop, newInf);
    }

    public static String getProperty(String s, String def) {
        return props.getProperty(s, def);
    }

    /** Forgets a key, so that readers fall back to their default again. */
    public static void removeProperty(final String s) {
        props.remove(s);
    }

    /** Every key currently held, file and database rows alike. A copy. */
    public static Set<String> propertyNames() {
        return props.stringPropertyNames();
    }

    /**
     * {@code Settings.ini} as it is on disk now, read exactly the way the
     * static initialiser read it at startup. For {@code LiveSettings}, which
     * compares it against what the server is running.
     */
    public static Properties readSettingsFile() throws IOException {
        final Properties fresh = new Properties();
        try (InputStreamReader fr = new InputStreamReader(new FileInputStream(SETTINGS_FILE), StandardCharsets.UTF_8)) {
            fresh.load(fr);
        }
        return fresh;
    }

    public static final String SETTINGS_FILE = "Settings.ini";
}
