package server;

import client.ISkill;
import client.MapleCharacter;
import client.SkillFactory;
import client.inventory.IItem;
import client.inventory.MapleInventoryType;
import constants.ItemConstants;
import constants.JobConstants;
import database.DatabaseConnection;
import handling.channel.ChannelServer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import server.maps.MapleMap;

/**
 * Special effects of equipment and other items, table {@code equip_effects},
 * edited on the panel's 道具效果 page: more monsters and a faster respawn on the
 * map the owner is on, a pet that loots from further away ({@link PetLoot}), and
 * a skill while they have it ({@link MapleCharacter#refreshEquipSkills}).
 *
 * <p>Equipment always counts while it is worn. {@code in_bag} and
 * {@code in_storage} make an item count in the inventory and in the storage
 * as well, which is the only way for everything that can't be worn. The storage
 * belongs to the account, so there it counts for every character. How many of
 * an item there are makes no difference.
 *
 * <p>The first two count for the whole map, and only on ordinary fields
 * ({@link MapleMap#isField()}). Several effects on one map don't add up: the
 * highest of each kind counts, whoever has it. The range of the pet is only
 * for the owner, on every map, and the highest counts as well. So does the
 * highest level of a skill.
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

    /** @param level at least 1 */
    public record Skill(int id, int level) {
    }

    /** The items with one kind of effect, by the place where they count. Not changed after {@link #load}. */
    static final class Items<T> {

        private final Map<Integer, T> worn = new HashMap<>();
        /** By tab, so that only the tabs that matter are searched. */
        private final Map<MapleInventoryType, Map<Integer, T>> bag = new EnumMap<>(MapleInventoryType.class);
        private final Map<Integer, T> stored = new HashMap<>();

        void add(final int item, final T value, final boolean inBag, final boolean inStorage) {
            if (ItemConstants.isEquip(item)) {
                worn.put(item, value);
            }
            if (inBag) {
                bag.computeIfAbsent(ItemConstants.getInventoryType(item), type -> new HashMap<>()).put(item, value);
            }
            if (inStorage) {
                stored.put(item, value);
            }
        }

        boolean isEmpty() {
            return worn.isEmpty() && !isCarried();
        }

        /** Whether anything counts without being worn. */
        boolean isCarried() {
            return !bag.isEmpty() || !stored.isEmpty();
        }

        void forEach(final MapleCharacter chr, final Consumer<T> action) {
            if (!isEmpty()) {
                // The storage is missing if the database failed at login
                final MapleStorage storage = chr.getStorage();
                forEach(chr::getInventory, storage == null ? Set.of() : storage.getItemIds(), action);
            }
        }

        void forEach(final Function<MapleInventoryType, ? extends Iterable<IItem>> inventory, final Set<Integer> storage,
                final Consumer<T> action) {
            if (!worn.isEmpty()) {
                find(worn, inventory.apply(MapleInventoryType.EQUIPPED), action);
            }
            bag.forEach((type, items) -> find(items, inventory.apply(type), action));
            stored.forEach((item, value) -> {
                if (storage.contains(item)) {
                    action.accept(value);
                }
            });
        }

        private static <T> void find(final Map<Integer, T> items, final Iterable<IItem> inventory, final Consumer<T> action) {
            for (final IItem item : inventory) {
                final T value = items.get(item.getItemId());
                if (value != null) {
                    action.accept(value);
                }
            }
        }
    }

    /** Only items that change the monsters: a map with an effect has its own respawn timing. */
    private static volatile Items<Effect> effects = new Items<>();
    private static volatile Items<Integer> petRanges = new Items<>();
    private static volatile Items<Skill> skills = new Items<>();

    private EquipEffects() {
    }

    /** Reads the table again. Takes effect at once, but the skills need {@link #refreshPlayers}. */
    public static void load() throws SQLException {
        final Items<Effect> fresh = new Items<>();
        final Items<Integer> ranges = new Items<>();
        final Items<Skill> given = new Items<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM equip_effects");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                final int item = rs.getInt("itemid");
                final boolean inBag = rs.getBoolean("in_bag");
                final boolean inStorage = rs.getBoolean("in_storage");
                final Effect effect = new Effect(clamp(rs.getBigDecimal("mob_count")), clamp(rs.getBigDecimal("spawn_speed")));
                if (effect.mobCount() > NONE || effect.spawnSpeed() > NONE) {
                    fresh.add(item, effect, inBag, inStorage);
                }
                final int range = rs.getInt("pet_loot_range");
                if (range > 0) {
                    ranges.add(item, Math.min(range, MAX_PET_RANGE), inBag, inStorage);
                }
                final Skill skill = new Skill(rs.getInt("skillid"), rs.getInt("skill_level"));
                if (skill.id() > 0 && skill.level() > 0) {
                    given.add(item, skill, inBag, inStorage);
                }
            }
        }
        effects = fresh;
        petRanges = ranges;
        skills = given;
    }

    /** At startup: without the table the server runs, just without effects. */
    public static void initialize() {
        try {
            load();
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "讀取道具效果失敗，這次啟動沒有道具效果", e);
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

    /** Whether an item gives a skill without being worn, so that every change of the inventory matters. */
    public static boolean hasCarriedSkills() {
        return skills.isCarried();
    }

    /** How far the pets of this character loot by themselves, 0 = not at all. */
    public static int petRange(final MapleCharacter chr) {
        final int[] best = {0};
        petRanges.forEach(chr, range -> best[0] = Math.max(best[0], range));
        return best[0];
    }

    /** The skills of what the character wears and has, id to level. */
    public static Map<Integer, Byte> skills(final MapleCharacter chr) {
        final Map<Integer, Byte> out = new HashMap<>();
        skills.forEach(chr, given -> {
            // The table can be edited by hand, and the WZ files can have changed since
            if (skillProblem(given.id()) == null) {
                final int level = Math.min(given.level(), SkillFactory.getSkill(given.id()).getMaxLevel());
                out.merge(given.id(), (byte) level, (a, b) -> a > b ? a : b);
            }
        });
        return out;
    }

    /** After {@link #load}: every player gets or loses skills at once. */
    public static void refreshPlayers() {
        for (final ChannelServer channel : ChannelServer.getAllInstances()) {
            for (final MapleCharacter chr : channel.getPlayerStorage().getAllCharacters()) {
                refresh(chr);
            }
        }
    }

    /** {@link MapleCharacter#refreshEquipSkills} on the thread of the player's packets. */
    public static void refresh(final MapleCharacter chr) {
        try {
            chr.getClient().getSession().execute(() -> {
                if (chr.getClient().getPlayer() == chr) {
                    chr.refreshEquipSkills();
                }
            });
        } catch (final RuntimeException e) {
            // The server is shutting down
            LOG.log(System.Logger.Level.DEBUG, "Unable to refresh the skills of " + chr.getName(), e);
        }
    }

    /** Why an item can't give this skill, for the panel. Null if it can. */
    public static String skillProblem(final int id) {
        final ISkill skill = SkillFactory.getSkill(id);
        return skill == null || skill.getMaxLevel() <= 0 || !JobConstants.isApplicableSkill(id) ? "找不到這個技能代碼" : unusable(id);
    }

    /** The part of {@link #skillProblem} that only needs the id. */
    static String unusable(final int id) {
        // The client only lets skills with another digit here be put on a key
        final int kind = id / 1000 % 10;
        if (kind == 0 || kind == 9) {
            return "這是被動技能，不能放在快捷鍵，請選擇主動技能";
        }
        if (isComboStep(id)) {
            return "這是連續技的其中一段，不能單獨放在快捷鍵";
        }
        if (JobConstants.isMulungSkill(id) || JobConstants.isPyramidSkill(id)) {
            return "這個技能只能在武陵道場或金字塔使用";
        }
        if (id == 9001004 || id == 9101004) {
            return "隱身是管理員專用的技能";
        }
        return null;
    }

    /** The client (0x0076E337 in v113) keeps these Aran skills off the keys as well. */
    private static boolean isComboStep(final int id) {
        return id >= 20000014 && id <= 20000016 || id == 21000002
                || id == 21100001 || id == 21100002 || id == 21100004 || id == 21100005
                || id == 21110003 || id == 21110004 || id >= 21110006 && id <= 21110008
                || id >= 21120005 && id <= 21120007 || id == 21120009 || id == 21120010;
    }

    /** What counts on the map now, null if nothing does. */
    public static Effect of(final MapleMap map) {
        final Items<Effect> current = effects;
        if (current.isEmpty() || !map.isField()) {
            return null;
        }
        final Effect[] best = {null};
        for (final MapleCharacter chr : map.getCharactersThreadsafe()) {
            if (chr.getEventInstance() != null) {
                continue;
            }
            current.forEach(chr, effect -> best[0] = best[0] == null ? effect : best[0].max(effect));
        }
        return best[0];
    }
}
