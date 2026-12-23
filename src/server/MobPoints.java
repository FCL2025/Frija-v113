package server;

import client.MapleCharacter;
import database.DatabaseConnection;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntUnaryOperator;

/**
 * Points for killing monsters: the rows with item 0 in {@code drop_data_global},
 * edited on the panel's 掉寶 page. A row has a chance and a range of points, and
 * every row is rolled on its own.
 *
 * <p>{@link #KIND_KEY} decides between CASH and Maple points, {@link #LIMIT_KEY}
 * is how many an account can get in one day. The day ends at midnight of the
 * server's clock. What an account got is kept in memory and written to
 * {@code mob_points_daily} together with the points themselves
 * ({@code CharacterRepository.saveToDB}), so that a crash loses both or neither.
 */
public final class MobPoints {

    private static final System.Logger LOG = System.getLogger(MobPoints.class.getName());

    /** true = Maple points, false = CASH */
    public static final String KIND_KEY = "tms.MobMaplePoints";
    /** 0 = no limit */
    public static final String LIMIT_KEY = "tms.MobPointsDailyLimit";

    private static final int CASH = 1;
    private static final int MAPLE_POINTS = 2;

    /** What an account got on a day. Only changed under its own lock. */
    private static final class Today {

        LocalDate day;
        int points;
        boolean told;
    }

    private static final Map<Integer, Today> ACCOUNTS = new ConcurrentHashMap<>();

    private MobPoints() {
    }

    private static int limit() {
        final String value = ServerProperties.getProperty(LIMIT_KEY, "").trim();
        try {
            return value.isEmpty() ? 0 : Integer.parseInt(value);
        } catch (final NumberFormatException e) {
            // Settings.ini is not checked at startup, and a kill must not fail here
            return 0;
        }
    }

    /** The part of {@code amount} that still fits below the limit. */
    static int allowed(final int amount, final int already, final int limit) {
        return limit <= 0 ? amount : Math.clamp((long) limit - already, 0, amount);
    }

    /** The points of one kill, before the limit. {@code rate} is everything that multiplies them. */
    static int amount(final int min, final int max, final double rate, final IntUnaryOperator random) {
        final int low = Math.max(0, Math.min(min, max));
        final int high = Math.max(min, max);
        final int base = high <= low ? low : low + random.applyAsInt(high - low + 1);
        return (int) Math.min(Integer.MAX_VALUE, base * rate);
    }

    /** A row of the table was hit. */
    public static void drop(final MapleCharacter chr, final int min, final int max, final int channelRate) {
        final double rate = channelRate * (chr.getStat().cashBuff / 100.0) * chr.getCashMod();
        final int amount = amount(min, max, rate, Randomizer::nextInt);
        if (amount <= 0) {
            return;
        }
        final int limit = limit();
        final Today today = ACCOUNTS.computeIfAbsent(chr.getAccountID(), id -> new Today());
        final int given;
        final boolean tell;
        synchronized (today) {
            final LocalDate now = LocalDate.now();
            if (!now.equals(today.day)) {
                today.points = today.day == null ? read(chr.getAccountID(), now) : 0;
                today.day = now;
                today.told = false;
            }
            given = allowed(amount, today.points, limit);
            if (given > 0 && !chr.modifyCSPoints(isMaplePoints() ? MAPLE_POINTS : CASH, given, true)) {
                return;
            }
            today.points = (int) Math.min(Integer.MAX_VALUE, (long) today.points + given);
            tell = limit > 0 && today.points >= limit && !today.told;
            today.told |= tell;
        }
        if (tell) {
            chr.dropMessage(5, "今天的打怪點數已經達到上限 " + limit + " 點，明天再繼續吧！");
        }
    }

    public static boolean isMaplePoints() {
        return Boolean.parseBoolean(ServerProperties.getProperty(KIND_KEY, "false").trim());
    }

    private static int read(final int account, final LocalDate day) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT points FROM mob_points_daily WHERE accountid = ? AND day = ?")) {
            ps.setInt(1, account);
            ps.setDate(2, Date.valueOf(day));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.WARNING, "讀取帳號 " + account + " 今天的打怪點數失敗，從 0 開始計算", e);
            return 0;
        }
    }

    /** Part of the transaction that saves the points of the account. */
    public static void save(final Connection con, final int account) throws SQLException {
        final Today today = ACCOUNTS.get(account);
        if (today == null) {
            return;
        }
        final LocalDate day;
        final int points;
        synchronized (today) {
            day = today.day;
            points = today.points;
        }
        if (day == null) {
            return;
        }
        try (PreparedStatement ps = con.prepareStatement("REPLACE INTO mob_points_daily (accountid, day, points) VALUES (?, ?, ?)")) {
            ps.setInt(1, account);
            ps.setDate(2, Date.valueOf(day));
            ps.setInt(3, points);
            ps.executeUpdate();
        }
    }
}
