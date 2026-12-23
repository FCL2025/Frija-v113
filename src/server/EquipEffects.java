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
 * wearer is on, and a pet that loots from further away ({@link PetLoot}).
 *
 * <p>The first two count for the whole map, and only on ordinary fields
 * ({@link MapleMap#isField()}). Several effects on one map don't add up: the
 * highest of each kind counts, whoever wears it. The range of the pet is only
 * for the wearer, on every map, and the highest counts as well.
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
    /** Range of the pet in pixels, 0 = no effect. */
    public static final int MIN_PET_RANGE = 50;
    public static final int MAX_PET_RANGE = 2000;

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

    /** Only equipment that changes the monsters: a map with an effect has its own respawn timing. */
    private static volatile Map<Integer, Effect> effects = Map.of();
    private static volatile Map<Integer, Integer> petRanges = Map.of();

    private EquipEffects() {
    }

    /** Reads the table again. Takes effect at once. */
    public static void load() throws SQLException {
        final Map<Integer, Effect> fresh = new HashMap<>();
        final Map<Integer, Integer> ranges = new HashMap<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT itemid, mob_count, spawn_speed, pet_loot_range FROM equip_effects");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                final int item = rs.getInt("itemid");
                final Effect effect = new Effect(clamp(rs.getBigDecimal("mob_count")), clamp(rs.getBigDecimal("spawn_speed")));
                if (effect.mobCount() > NONE || effect.spawnSpeed() > NONE) {
                    fresh.put(item, effect);
                }
                final int range = rs.getInt("pet_loot_range");
                if (range > 0) {
                    ranges.put(item, Math.min(range, MAX_PET_RANGE));
                }
            }
        }
        effects = Map.copyOf(fresh);
        petRanges = Map.copyOf(ranges);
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

    public static boolean hasPetRanges() {
        return !petRanges.isEmpty();
    }

    /** How far the pets of this character loot by themselves, 0 = not at all. */
    public static int petRange(final MapleCharacter chr) {
        final Map<Integer, Integer> current = petRanges;
        int best = 0;
        for (final IItem item : chr.getInventory(MapleInventoryType.EQUIPPED)) {
            best = Math.max(best, current.getOrDefault(item.getItemId(), 0));
        }
        return best;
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
