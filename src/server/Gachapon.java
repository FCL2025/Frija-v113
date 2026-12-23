package server;

import client.MapleCharacter;
import client.MapleClient;
import client.inventory.IItem;
import client.inventory.MapleInventoryType;
import constants.ItemConstants;
import database.DatabaseConnection;
import handling.world.Broadcast;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntUnaryOperator;
import tools.packet.ChatPacket;

/**
 * The gachapon machines, tables {@code gachapon_machines} and
 * {@code gachapon_prizes}, edited on the panel's 轉蛋機 page.
 *
 * <p>A machine is an NPC. While it is enabled, talking to the NPC runs
 * {@link #SCRIPT} for every one of them, whatever script or shop the NPC has.
 * The script is only the conversation; drawing, tickets and room in the
 * inventory are decided here.
 *
 * <p>A chance is out of {@link #TOTAL}, like in {@code drop_data}. Prizes
 * without one share what the others leave, in equal parts.
 */
public final class Gachapon {

    private static final System.Logger LOG = System.getLogger(Gachapon.class.getName());

    /** Below {@code Libs/scripts}, without the extension. */
    public static final String SCRIPT = "custom/08_轉蛋機/轉蛋機";
    /** 100%. */
    public static final int TOTAL = 1_000_000;
    /** How often a player can draw with one click. */
    public static final int MAX_TIMES = 50;

    /** @param chance out of {@link #TOTAL}, null for an equal share of the rest */
    public record Prize(int itemId, int quantity, Integer chance, boolean announce) {
    }

    /**
     * @param minLevel 0 = no limit, the same for {@code maxLevel}
     * @param prizes only those the server has data for
     */
    public record Machine(int npcId, String name, int ticket, int ticketCount, int minLevel, int maxLevel,
            boolean enabled, List<Prize> prizes) {

        /** How likely a prize is, in percent. */
        public double percent(final Prize prize) {
            final int fixed = fixed(prizes);
            final long shared = prizes.stream().filter(p -> p.chance() == null).count();
            if (prize.chance() == null) {
                return Math.max(0, TOTAL - fixed) * 100.0 / TOTAL / shared;
            }
            return prize.chance() * 100.0 / total(fixed, shared);
        }

        /** The prizes, the rarest first. For scripts. */
        public Prize[] byChance() {
            return prizes.stream().sorted((a, b) -> Double.compare(percent(a), percent(b))).toArray(Prize[]::new);
        }
    }

    /** What happened. {@code problem} tells why it stopped early, or is null. */
    public record Result(int done, Map<Prize, Integer> won, String problem) {

        /** For scripts. */
        public Prize[] prizes() {
            return won.keySet().toArray(Prize[]::new);
        }

        public int count(final Prize prize) {
            return won.getOrDefault(prize, 0);
        }
    }

    private static volatile Map<Integer, Machine> machines = Map.of();

    private Gachapon() {
    }

    /** Reads both tables again. Takes effect at the next draw. */
    public static void load() throws SQLException {
        final MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        final Map<Integer, List<Prize>> prizes = new HashMap<>();
        final Map<Integer, List<Integer>> missing = new TreeMap<>();
        final Map<Integer, Machine> fresh = new HashMap<>();
        try (Connection con = DatabaseConnection.getConnection()) {
            try (PreparedStatement ps = con.prepareStatement("SELECT * FROM gachapon_prizes ORDER BY id");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    final int npc = rs.getInt("npcid");
                    final int item = rs.getInt("itemid");
                    if (!ii.itemFileExists(item)) {
                        missing.computeIfAbsent(npc, k -> new ArrayList<>()).add(item);
                        continue;
                    }
                    final int value = rs.getInt("chance");
                    // Has to follow at once: it is about the column read last
                    final Integer chance = rs.wasNull() ? null : value;
                    prizes.computeIfAbsent(npc, k -> new ArrayList<>()).add(new Prize(item,
                            Math.max(1, rs.getInt("quantity")), chance, rs.getBoolean("announce")));
                }
            }
            try (PreparedStatement ps = con.prepareStatement("SELECT * FROM gachapon_machines");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    final int npc = rs.getInt("npcid");
                    fresh.put(npc, new Machine(npc, rs.getString("name"), rs.getInt("ticket"), Math.max(1, rs.getInt("ticket_count")),
                            rs.getInt("min_level"), rs.getInt("max_level"), rs.getBoolean("enabled"),
                            List.copyOf(prizes.getOrDefault(npc, List.of()))));
                }
            }
        }
        machines = Map.copyOf(fresh);
        if (!missing.isEmpty()) {
            final StringBuilder sb = new StringBuilder("[轉蛋機] WZ 裡沒有這些道具，不會被抽到：");
            missing.forEach((npc, items) -> sb.append(System.lineSeparator()).append("  ").append(npc).append("：").append(items));
            LOG.log(System.Logger.Level.WARNING, sb.toString());
        }
    }

    /** At startup: without the tables the server runs, just without these machines. */
    public static void initialize() {
        try {
            load();
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "讀取轉蛋機失敗，這次啟動沒有轉蛋機", e);
        }
    }

    /** The machine of an NPC, null if it has none or it is switched off. */
    public static Machine active(final int npcId) {
        final Machine machine = machines.get(npcId);
        return machine != null && machine.enabled() ? machine : null;
    }

    static int fixed(final List<Prize> prizes) {
        return prizes.stream().filter(p -> p.chance() != null).mapToInt(Prize::chance).sum();
    }

    /** Less than 100% without a prize that takes the rest happens when an item is missing. */
    private static int total(final int fixed, final long shared) {
        return shared > 0 ? Math.max(TOTAL, fixed) : fixed;
    }

    /**
     * @param random answers a number from 0 to below its argument
     * @return null if there is nothing to win
     */
    static Prize draw(final List<Prize> prizes, final IntUnaryOperator random) {
        final int fixed = fixed(prizes);
        final List<Prize> shared = prizes.stream().filter(p -> p.chance() == null).toList();
        final int total = total(fixed, shared.size());
        if (total <= 0) {
            return null;
        }
        int roll = random.applyAsInt(total);
        for (final Prize prize : prizes) {
            if (prize.chance() != null) {
                roll -= prize.chance();
                if (roll < 0) {
                    return prize;
                }
            }
        }
        return shared.get(random.applyAsInt(shared.size()));
    }

    /** Slots one prize can need. A stack is never smaller than what {@code slotMax} says. */
    private static int slots(final MapleClient c, final Prize prize) {
        if (ItemConstants.getInventoryType(prize.itemId()) == MapleInventoryType.EQUIP || ItemConstants.isPet(prize.itemId())) {
            return prize.quantity();
        }
        if (ItemConstants.isRechargable(prize.itemId())) {
            return 1;
        }
        final int slotMax = Math.max(1, MapleItemInformationProvider.getInstance().getSlotMax(c, prize.itemId()));
        return (prize.quantity() + slotMax - 1) / slotMax;
    }

    /** Room for any prize, otherwise a full inventory would decide what can be won without costing a ticket. */
    private static String missingRoom(final MapleClient c, final Machine machine) {
        final Map<MapleInventoryType, Integer> needed = new EnumMap<>(MapleInventoryType.class);
        for (final Prize prize : machine.prizes()) {
            needed.merge(ItemConstants.getInventoryType(prize.itemId()), slots(c, prize), Math::max);
        }
        final List<String> full = new ArrayList<>();
        needed.forEach((type, slots) -> {
            if (c.getPlayer().getInventory(type).getNumFreeSlot() < slots) {
                full.add(switch (type) {
                    case EQUIP -> "裝備";
                    case USE -> "消耗";
                    case SETUP -> "裝飾";
                    case ETC -> "其他";
                    default -> "特殊";
                } + "欄 " + slots + " 格");
            }
        });
        return full.isEmpty() ? null : "背包空間不足，請先空出：" + String.join("、", full) + "。";
    }

    /** Why this player can't draw now, or null. */
    public static String problem(final MapleClient c, final Machine machine) {
        final int level = c.getPlayer().getLevel();
        if (machine.prizes().isEmpty()) {
            return "這台轉蛋機正在補貨，暫時無法使用。";
        }
        if (machine.minLevel() > 0 && level < machine.minLevel()) {
            return "這台轉蛋機要 " + machine.minLevel() + " 等以上才能使用。";
        }
        if (machine.maxLevel() > 0 && level > machine.maxLevel()) {
            return "這台轉蛋機只有 " + machine.maxLevel() + " 等以下才能使用。";
        }
        if (c.getPlayer().getInventory(ItemConstants.getInventoryType(machine.ticket())).countById(machine.ticket()) < machine.ticketCount()) {
            return "你的 #b#t" + machine.ticket() + "##k 不夠。";
        }
        return missingRoom(c, machine);
    }

    /** Draws up to {@code times} times and stops as soon as something is in the way. */
    public static Result spin(final MapleClient c, final Machine machine, final int times) {
        final Map<Prize, Integer> won = new LinkedHashMap<>();
        int done = 0;
        String problem = null;
        while (done < Math.min(times, MAX_TIMES)) {
            problem = problem(c, machine);
            if (problem != null) {
                break;
            }
            final Prize prize = draw(c.getPlayer(), machine);
            if (prize == null) {
                problem = "你已經有這台轉蛋機的所有獎品了。";
                break;
            }
            final MapleInventoryType type = ItemConstants.getInventoryType(machine.ticket());
            MapleInventoryManipulator.removeById(c, type, machine.ticket(), machine.ticketCount(), true, false);
            final IItem item = give(c, prize);
            if (item == null) {
                // Everything was checked before, so this is an error of the data
                LOG.log(System.Logger.Level.WARNING, "[轉蛋機] " + machine.npcId() + " 無法發放 " + prize + "，已退回轉蛋券");
                MapleInventoryManipulator.addById(c, machine.ticket(), (short) machine.ticketCount());
                problem = "有一個獎品無法發放，轉蛋券已經退回。";
                break;
            }
            won.merge(prize, 1, Integer::sum);
            done++;
            if (prize.announce()) {
                Broadcast.broadcastMessage(ChatPacket.getGachaponMega("[" + machine.name() + "] " + c.getPlayer().getName(),
                        " : 從轉蛋機轉到了!", item, (byte) 1, c.getChannel() - 1).getBytes());
            }
        }
        return new Result(done, won, problem);
    }

    /** A prize of which one can have only one is drawn again if the player has it. */
    private static Prize draw(final MapleCharacter chr, final Machine machine) {
        final MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        final Prize prize = draw(machine.prizes(), Randomizer::nextInt);
        if (prize == null || !owned(ii, chr, prize)) {
            return prize;
        }
        return draw(machine.prizes().stream().filter(p -> !owned(ii, chr, p)).toList(), Randomizer::nextInt);
    }

    private static boolean owned(final MapleItemInformationProvider ii, final MapleCharacter chr, final Prize prize) {
        return ii.isPickupRestricted(prize.itemId()) && chr.haveItem(prize.itemId(), 1, true, true);
    }

    private static IItem give(final MapleClient c, final Prize prize) {
        final int id = prize.itemId();
        if (ItemConstants.getInventoryType(id) != MapleInventoryType.EQUIP && !ItemConstants.isPet(id)) {
            return MapleInventoryManipulator.addGachaponPrize(c, id, (short) prize.quantity());
        }
        IItem item = null;
        for (int i = 0; i < prize.quantity(); i++) {
            item = MapleInventoryManipulator.addGachaponPrize(c, id, (short) 1);
        }
        return item;
    }
}
