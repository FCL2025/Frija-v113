package server;

import client.MapleCharacter;
import client.inventory.IItem;
import client.inventory.MapleInventoryType;
import database.DatabaseConnection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import server.maps.MapleMap;

/**
 * Special effects of equipment, table {@code equip_effects}, edited on the
 * panel's 裝備效果 page: more monsters and a faster respawn on the map the
 * wearer is on.
 *
 * <p>They count for the whole map, and only on ordinary fields
 * ({@link MapleMap#isField()}). Several effects on one map don't add up: the
 * highest of each kind counts, whoever wears it.
 *
 * <p>Rates are kept in tenths, so 15 is 1.5 times. One decimal is all the panel
 * offers, and integers round exactly.
 */
public final class EquipEffects {

    private static final System.Logger LOG = System.getLogger(EquipEffects.class.getName());

    /** 1.0 times, no effect. */
    public static final int NONE = 10;
    /** 5.0 times. */
    public static final int MAX = 50;

    /**
     * @param mobCount how many monsters the map holds, in tenths
     * @param spawnSpeed how much faster they respawn, in tenths
     */
    public record Effect(int mobCount, int spawnSpeed) {

        /** The higher value of each kind. */
        Effect max(final Effect other) {
            return new Effect(Math.max(mobCount, other.mobCount), Math.max(spawnSpeed, other.spawnSpeed));
        }

        /** Rounded half up. */
        public int monsters(final int normal) {
            return (normal * mobCount + NONE / 2) / NONE;
        }

        /** Milliseconds between two respawns. */
        public int interval(final int normal) {
            return (normal * NONE + spawnSpeed / 2) / spawnSpeed;
        }
    }

    private static volatile Map<Integer, Effect> effects = Map.of();

    private EquipEffects() {
    }

    /** Reads the table again. Takes effect at the next respawn. */
    public static void load() throws SQLException {
        final Map<Integer, Effect> fresh = new HashMap<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT itemid, mob_count, spawn_speed FROM equip_effects");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                fresh.put(rs.getInt("itemid"), new Effect(clamp(rs.getBigDecimal("mob_count")), clamp(rs.getBigDecimal("spawn_speed"))));
            }
        }
        effects = Map.copyOf(fresh);
    }

    /** At startup: without the table the server runs, just without effects. */
    public static void initialize() {
        try {
            load();
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "讀取裝備效果失敗，這次啟動沒有裝備效果", e);
        }
    }

    /** The table can be edited by hand, so a value out of range must not reach the map. */
    private static int clamp(final BigDecimal rate) {
        return Math.clamp(tenths(rate.setScale(1, RoundingMode.HALF_UP)), NONE, MAX);
    }

    /** @throws ArithmeticException if the rate has more than one decimal */
    public static int tenths(final BigDecimal rate) {
        return rate.movePointRight(1).intValueExact();
    }

    public static boolean isEmpty() {
        return effects.isEmpty();
    }

    /** What counts on the map now, null if nothing does. */
    public static Effect of(final MapleMap map) {
        final Map<Integer, Effect> current = effects;
        if (current.isEmpty() || !map.isField()) {
            return null;
        }
        Effect best = null;
        for (final MapleCharacter chr : map.getCharactersThreadsafe()) {
            if (chr.getEventInstance() != null) {
                continue;
            }
            for (final IItem item : chr.getInventory(MapleInventoryType.EQUIPPED)) {
                final Effect effect = current.get(item.getItemId());
                if (effect != null) {
                    best = best == null ? effect : best.max(effect);
                }
            }
        }
        return best;
    }
}
