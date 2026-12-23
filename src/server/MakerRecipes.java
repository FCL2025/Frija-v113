package server;

import client.MapleClient;
import database.DatabaseConnection;
import handling.MaplePacket;
import handling.channel.ChannelServer;
import java.io.File;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import provider.MapleData;
import provider.MapleDataProviderFactory;
import provider.MapleDataTool;
import server.MakerRecipe.Custom;
import server.MakerRecipe.Material;
import server.MakerRecipe.Quest;
import server.MakerRecipe.Reward;
import tools.packet.MakerPacket;

/**
 * What can be made with the Maker skill (強化合成): {@code Etc.wz/ItemMake.img}
 * with the changes of the table {@code maker_recipes} on top, which the panel's
 * 強化合成 page edits.
 *
 * <p>The client builds its list from its own copy of {@code ItemMake.img}, so
 * the changes, and only those, are sent to Frija-TMSLauncher
 * ({@code Hook/ItemMaker.cpp}): when a character enters a channel and to
 * everyone when something changes. A client without the launcher keeps the
 * original list; the server decides in any case, see {@code ItemMakerHandler}.
 */
public final class MakerRecipes {

    private static final System.Logger LOG = System.getLogger(MakerRecipes.class.getName());

    private static volatile Map<Integer, MakerRecipe> wz = Map.of();
    private static volatile Map<Integer, Custom> custom = Map.of();
    private static volatile Map<Integer, String> broken = Map.of();
    private static volatile Map<Integer, MakerRecipe> active = Map.of();
    private static volatile List<MaplePacket> packets = List.of();

    private MakerRecipes() {
    }

    /** At startup: without the table the server runs with the recipes of the WZ. */
    public static void initialize() {
        wz = readWz();
        active = wz;
        packets = MakerPacket.recipes(List.of());
        try {
            load();
        } catch (final SQLException e) {
            LOG.log(System.Logger.Level.ERROR, "讀取強化合成的設定失敗，這次啟動使用 WZ 的配方", e);
        }
    }

    /** Reads everything again, for {@link WzReload}. An error leaves the old data in use. */
    public static void reload() {
        wz = readWz();
        try {
            load();
        } catch (final SQLException e) {
            throw new IllegalStateException("讀取強化合成的設定失敗", e);
        }
    }

    /** Reads the table again and tells everyone online. */
    public static synchronized void load() throws SQLException {
        final MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        final Map<Integer, Custom> fresh = new LinkedHashMap<>();
        final Map<Integer, String> skipped = new LinkedHashMap<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM maker_recipes ORDER BY itemid");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                final int item = rs.getInt("itemid");
                try {
                    final Custom row = row(rs, wz.get(item));
                    // The client would show an empty slot without a name for these
                    final List<Integer> missing = items(row.recipe()).filter(id -> !ii.itemFileExists(id)).boxed().toList();
                    if (row.enabled() && !missing.isEmpty()) {
                        skipped.put(item, "WZ 裡沒有道具 " + String.join("、", missing.stream().map(String::valueOf).toList()));
                    } else {
                        fresh.put(item, row);
                    }
                } catch (final IllegalArgumentException e) {
                    skipped.put(item, "資料格式不正確：" + e.getMessage());
                }
            }
        }
        if (!skipped.isEmpty()) {
            final StringBuilder sb = new StringBuilder("[強化合成] 這些設定不會生效：");
            skipped.forEach((item, reason) -> sb.append(System.lineSeparator()).append("  ").append(item).append("：").append(reason));
            LOG.log(System.Logger.Level.WARNING, sb.toString());
        }
        broken = Collections.unmodifiableMap(skipped);
        custom = Collections.unmodifiableMap(fresh);
        active = Collections.unmodifiableMap(MakerRecipe.merge(wz, fresh));
        packets = MakerPacket.recipes(List.copyOf(fresh.values()));
        for (final ChannelServer cs : ChannelServer.getAllInstances()) {
            packets.forEach(cs::broadcastPacket);
        }
    }

    private static Custom row(final ResultSet rs, final MakerRecipe original) throws SQLException {
        final boolean conditions = original != null && rs.getBoolean("conditions");
        return new Custom(rs.getBoolean("enabled"), new MakerRecipe(rs.getInt("itemid"),
                rs.getInt("jobs") & MakerRecipe.ALL_JOBS,
                Math.clamp(rs.getInt("req_level"), 0, MakerRecipe.MAX_LEVEL),
                rs.getInt("skill_level"),
                Math.clamp(rs.getInt("meso"), 0, MakerRecipe.MAX_MESO),
                Math.max(1, rs.getInt("quantity")),
                Math.clamp(rs.getInt("tuc"), 0, MakerRecipe.MAX_GEMS),
                rs.getInt("catalyst"),
                conditions ? original.reqItem() : 0,
                conditions ? original.reqEquip() : 0,
                conditions ? original.quests() : List.of(),
                MakerRecipe.parseMaterials(rs.getString("materials")).stream().limit(MakerRecipe.MAX_MATERIALS).toList(),
                MakerRecipe.parseRewards(rs.getString("rewards")).stream().limit(MakerRecipe.MAX_REWARDS).toList()));
    }

    /** Every item a recipe needs data for. */
    private static IntStream items(final MakerRecipe recipe) {
        return IntStream.concat(IntStream.concat(IntStream.of(recipe.itemId()),
                recipe.catalyst() > 0 ? IntStream.of(recipe.catalyst()) : IntStream.empty()),
                IntStream.concat(recipe.materials().stream().mapToInt(Material::itemId),
                        recipe.rewards().stream().mapToInt(Reward::itemId)));
    }

    /** Null if the item can't be made. */
    public static MakerRecipe get(final int itemId) {
        return active.get(itemId);
    }

    /** The recipe of the WZ, null if the item has none. */
    public static MakerRecipe original(final int itemId) {
        return wz.get(itemId);
    }

    /** By item, in the order of the WZ. */
    public static Map<Integer, MakerRecipe> originals() {
        return wz;
    }

    /** Rows of the table that can't be used, with the reason. The recipe of the WZ stays in use, if there is one. */
    public static Map<Integer, String> broken() {
        return broken;
    }

    /** What the table changes, by item. */
    public static Map<Integer, Custom> customs() {
        return custom;
    }

    /** Synchronized with {@link #load}, so that a client never ends up with the old recipes. */
    public static synchronized void sendTo(final MapleClient c) {
        packets.forEach(c::send);
    }

    private static Map<Integer, MakerRecipe> readWz() {
        final MapleData root = MapleDataProviderFactory.getDataProvider(
                new File(System.getProperty("net.sf.odinms.wzpath") + "/Etc.wz")).getData("ItemMake.img");
        final Map<Integer, MakerRecipe> recipes = new LinkedHashMap<>();
        for (final MapleData jobs : root.getChildren()) {
            for (final MapleData item : jobs.getChildren()) {
                final MakerRecipe recipe = read(Integer.parseInt(jobs.getName()), item);
                recipes.put(recipe.itemId(), recipe);
            }
        }
        return Collections.unmodifiableMap(recipes);
    }

    private static MakerRecipe read(final int jobs, final MapleData item) {
        final List<Quest> quests = new ArrayList<>();
        final List<Material> materials = new ArrayList<>();
        final List<Reward> rewards = new ArrayList<>();
        for (final MapleData list : item.getChildren()) {
            for (final MapleData row : list.getChildren()) {
                switch (list.getName()) {
                    case "reqQuest" -> quests.add(new Quest(Integer.parseInt(row.getName()), MapleDataTool.getInt(row, 0)));
                    case "recipe" -> materials.add(new Material(MapleDataTool.getInt("item", row, 0), MapleDataTool.getInt("count", row, 1)));
                    case "randomReward" -> rewards.add(new Reward(MapleDataTool.getInt("item", row, 0),
                            Math.max(1, MapleDataTool.getInt("itemNum", row, 1)), MapleDataTool.getInt("prob", row, 0)));
                    default -> {
                    }
                }
            }
        }
        return new MakerRecipe(Integer.parseInt(item.getName()), jobs & MakerRecipe.ALL_JOBS,
                MapleDataTool.getInt("reqLevel", item, 0), MapleDataTool.getInt("reqSkillLevel", item, 0),
                MapleDataTool.getInt("meso", item, 0), Math.max(1, MapleDataTool.getInt("itemNum", item, 1)),
                MapleDataTool.getInt("tuc", item, 0), MapleDataTool.getInt("catalyst", item, 0),
                MapleDataTool.getInt("reqItem", item, 0), MapleDataTool.getInt("reqEquip", item, 0),
                quests, materials, rewards);
    }
}
