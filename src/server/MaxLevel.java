package server;

/**
 * The highest level a character can reach with experience ({@code tms.MaxLevel}).
 *
 * <p>From {@value #DEFAULT} on every level needs {@link Integer#MAX_VALUE}
 * experience, see {@code GameConstants.getExpNeededForLevel}. The level has 8
 * bits in the client and in most packets: above 255 only Frija-TMSLauncher
 * shows the real one, see {@link tools.packet.LevelTail}.
 *
 * <p>Lowering it doesn't change characters that are already above it, they only
 * stop gaining experience. The Knights of Cygnus keep their own limit of
 * {@value #KNIGHTS}.
 */
public final class MaxLevel {

    public static final String KEY = "tms.MaxLevel";
    /** The highest level of v113. */
    public static final int DEFAULT = 200;
    /** The status bar of the client has space for three digits. {@code Hook/MaxLevel.cpp} has the same value. */
    public static final int MAX = 999;
    private static final int KNIGHTS = 120;

    private static volatile int max = parse(ServerProperties.getProperty(KEY, ""));

    private MaxLevel() {
    }

    public static int get() {
        return max;
    }

    /** @param knight whether the job is one of the Knights of Cygnus */
    public static int get(final boolean knight) {
        return knight ? Math.min(max, KNIGHTS) : max;
    }

    /** For {@link LiveSettings}, which has validated the value. */
    static String set(final String value) {
        max = parse(value);
        return "目前上限 " + max + " 等";
    }

    /** {@code Settings.ini} is not validated at startup, so anything unusable is the default. */
    private static int parse(final String value) {
        try {
            final int n = Integer.parseInt(value.trim());
            return n >= 1 && n <= MAX ? n : DEFAULT;
        } catch (final NumberFormatException e) {
            return DEFAULT;
        }
    }
}
