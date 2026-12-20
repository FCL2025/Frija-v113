package server;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The damage skins of the client ({@code Effect2.wz}), which the server only
 * knows by {@code Libs/damageskins.txt}. The skin of a character is changed
 * with {@link client.MapleCharacter#setDamageSkin}.
 */
public final class DamageSkin {

    /** The look of the original client. */
    public static final int NONE = 0;

    private static final Logger log = LoggerFactory.getLogger(DamageSkin.class);
    private static final Path FILE = Path.of("Libs", "damageskins.txt");
    private static final Map<Integer, String> NAMES = load();

    private DamageSkin() {
    }

    public static boolean exists(final int id) {
        return id == NONE || NAMES.containsKey(id);
    }

    /** Empty if it has none. */
    public static String getName(final int id) {
        return NAMES.getOrDefault(id, "");
    }

    private static Map<Integer, String> load() {
        try (Reader reader = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            return parse(reader);
        } catch (final IOException e) {
            log.error("Unable to read {}, no damage skin can be chosen", FILE, e);
            return Map.of();
        }
    }

    static Map<Integer, String> parse(final Reader reader) throws IOException {
        final Properties lines = new Properties();
        lines.load(reader);
        final Map<Integer, String> names = new HashMap<>();
        for (final String key : lines.stringPropertyNames()) {
            try {
                names.put(Integer.valueOf(key), lines.getProperty(key).trim());
            } catch (final NumberFormatException e) {
                log.warn("Not a damage skin id in {}: {}", FILE, key);
            }
        }
        return Map.copyOf(names);
    }
}
