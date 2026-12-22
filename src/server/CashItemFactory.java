package server;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.PreparedStatement;
import database.DatabaseConnection;
import java.io.File;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;
import provider.MapleData;
import provider.MapleDataProvider;
import provider.MapleDataProviderFactory;
import provider.MapleDataTool;
import server.CashItemInfo.CashModInfo;

public class CashItemFactory {

    private static final System.Logger LOG = System.getLogger(CashItemFactory.class.getName());

    private static volatile CashItemFactory instance = new CashItemFactory();
    /** itemid / 10000 of a package, whose contents are in CashPackage.img. */
    private static final int PACKAGE_ITEM = 910;
    private final static int[] bestItems = new int[]{50400003, 50300092, 30200034, 50100010, 50300099};
    // volatile: read unsynchronized by getModInfo()/getAllModInfo() from any
    // handler thread, written under the initialize() lock below.
    private volatile boolean initialized = false;
    // These three are fully populated by initialize() and never written again,
    // so they're a load-once/read-many cache. Still ConcurrentHashMap:
    // getAllModInfo()/getPackageItems()'s "if (!initialized) initialize();" is
    // an unsynchronized check-then-act, so a handler thread can be reading one
    // of these while the startup thread is still filling it.
    private final Map<Integer, CashItemInfo> itemStats = new ConcurrentHashMap<>();
    private final Map<Integer, List<CashItemInfo>> itemPackage = new ConcurrentHashMap<>();
    private final Map<Integer, CashModInfo> itemMods = new ConcurrentHashMap<>();
    /** The tabs of the shop as serial / 100000, from Category.img. */
    private final Set<Integer> tabs = ConcurrentHashMap.newKeySet();
    private final MapleDataProvider data = MapleDataProviderFactory.getDataProvider(new File(System.getProperty("net.sf.odinms.wzpath") + "/Etc.wz"));

    /** Reads everything again, for {@link WzReload}. An error leaves the old data in use. */
    public static void reload() {
        final CashItemFactory fresh = new CashItemFactory();
        fresh.initialize();
        instance = fresh;
    }

    public static final CashItemFactory getInstance() {
        return instance;
    }

    protected CashItemFactory() {
    }

    public synchronized void initialize() {
        // getAllModInfo() calls this lazily via "if (!initialized) initialize();",
        // an unsynchronized check-then-act; guard against two threads racing
        // through that and both re-running the full load concurrently.
        if (initialized) {
            return;
        }
        LOG.log(System.Logger.Level.INFO, "Loading CashItemFactory :::");
        for (MapleData field : data.getData("Commodity.img").getChildren()) {
            final int itemId = MapleDataTool.getIntConvert("ItemId", field, 0);
            final int SN = MapleDataTool.getIntConvert("SN", field, 0);

            final int price = MapleDataTool.getIntConvert("Price", field, 0);

            final CashItemInfo stats = new CashItemInfo(itemId,
                    MapleDataTool.getIntConvert("Count", field, 1),
                    price, SN,
                    MapleDataTool.getIntConvert("Period", field, 0),
                    MapleDataTool.getIntConvert("Gender", field, 2),
                    MapleDataTool.getIntConvert("OnSale", field, 0) > 0 && CashModInfo.hasPrice(SN, 0, price),
                    field.getChildByPath("Gender") != null);

            if (SN > 0) {
                itemStats.put(SN, stats);
            }
        }
        loadPackages();
        loadTabs();
        loadModInfo();
        for (int i : itemStats.keySet()) {
            getItem(i); //init the modinfo's citem
        }
        initialized = true;
    }

    /**
     * Reads every package in CashPackage.img in one pass.
     *
     * <p>This used to be a {@code getPackageItems(itemId)} call per ItemId in
     * Commodity.img - about 7800 of them - and each of those re-opened and
     * re-parsed the whole of CashPackage.img into a fresh DOM before scanning
     * it linearly for one entry. Reading the file once and keying the result
     * by ItemId is the same data for one parse instead of thousands, and it
     * also means no handler thread ever has to touch that DOM again.
     */
    private void loadPackages() {
        final MapleData packages = data.getData("CashPackage.img");
        if (packages == null) {
            return;
        }
        for (MapleData pack : packages.getChildren()) {
            final MapleData sns = pack.getChildByPath("SN");
            if (sns == null) {
                continue;
            }
            final int itemId;
            try {
                itemId = Integer.parseInt(pack.getName());
            } catch (NumberFormatException e) {
                continue;
            }
            final List<CashItemInfo> packageItems = new ArrayList<>();
            for (MapleData d : sns.getChildren()) {
                // itemStats may not know the SN; the old code added the null too.
                packageItems.add(itemStats.get(Integer.valueOf(MapleDataTool.getIntConvert(d))));
            }
            itemPackage.put(itemId, packageItems);
        }
    }

    private void loadTabs() {
        for (final MapleData field : data.getData("Category.img").getChildren()) {
            tabs.add(MapleDataTool.getIntConvert("Category", field, 0) * 100 + MapleDataTool.getIntConvert("CategorySub", field, 0));
        }
    }

    /**
     * Whether Commodity.img has this serial. A row of cashshop_modified_items for
     * any other serial adds an item to the shop, see {@link #newItemProblem}.
     */
    public final boolean isInWz(final int sn) {
        if (!initialized) {
            initialize();
        }
        return itemStats.containsKey(sn);
    }

    /**
     * Why a serial that Commodity.img does not have cannot be sold, or null if
     * it can. The client accepts such an item but trusts the server: it ends
     * itself on a serial without a tab.
     */
    public final String newItemProblem(final int sn, final int itemid, final int price) {
        if (!tabs.contains(sn / 100000)) {
            return "SN 的前三碼不是商城的分頁";
        }
        if (price <= 0) {
            return "沒有設定價格（discount_price）";
        }
        if (itemid / 10000 == PACKAGE_ITEM) {
            return "套組只能用 Commodity.img 已有的 SN";
        }
        if (!MapleItemInformationProvider.getInstance().itemFileExists(itemid)) {
            return "WZ 沒有這個道具（itemid）";
        }
        return null;
    }

    /**
     * Loads cashshop_modified_items in one query.
     *
     * <p>The old code asked {@code WHERE serial = ?} once per SN found in
     * Commodity.img, so a 6.6k-row table cost ~7800 round trips - by far the
     * slowest thing in the whole startup. The table is small enough to read
     * whole, and the rows it does not have were being looked up for nothing.
     *
     * <p>Serials Commodity.img does not know are new items of the shop; those the
     * client could not show ({@link #newItemProblem}) are skipped. So are
     * items on sale without a price ({@link CashModInfo#hasPrice}), which
     * {@code CashShopDumper} used to add: they would be free.
     */
    private void loadModInfo() {
        loadModInfo(itemMods);
    }

    /**
     * Re-reads cashshop_modified_items into the live map, for the panel's cash
     * shop editor. Rows are loaded into a scratch map first so that a reader
     * on a handler thread never sees the map half-empty; then the serials the
     * table no longer has are dropped and the rest replaced in place.
     */
    public synchronized void reloadModInfo() {
        if (!initialized) {
            initialize();
            return;
        }
        final Map<Integer, CashModInfo> fresh = new java.util.HashMap<>();
        loadModInfo(fresh);
        itemMods.keySet().retainAll(fresh.keySet());
        itemMods.putAll(fresh);
        for (int i : itemStats.keySet()) {
            getItem(i);
        }
    }

    private void loadModInfo(final Map<Integer, CashModInfo> into) {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM cashshop_modified_items");
             ResultSet rs = ps.executeQuery()) {
            int noPrice = 0;
            final Map<String, List<Integer>> problems = new TreeMap<>();
            while (rs.next()) {
                final int sn = rs.getInt("serial");
                if (!itemStats.containsKey(sn)) {
                    if (rs.getInt("showup") <= 0) {
                        continue;
                    }
                    final String problem = newItemProblem(sn, rs.getInt("itemid"), rs.getInt("discount_price"));
                    if (problem != null) {
                        problems.computeIfAbsent(problem, k -> new ArrayList<>()).add(sn);
                        continue;
                    }
                    into.put(sn, CashNewItem.row(sn, rs.getInt("discount_price"), rs.getInt("mark"), rs.getInt("itemid"), rs.getInt("priority"), rs.getInt("period"), rs.getInt("gender"), rs.getInt("count"), rs.getInt("meso"), rs.getInt("unk_1"), rs.getInt("unk_2"), rs.getInt("unk_3")));
                    continue;
                }
                if (rs.getInt("showup") > 0 && !CashModInfo.hasPrice(sn, rs.getInt("discount_price"), itemStats.get(sn).getPrice())) {
                    noPrice++;
                    continue;
                }
                into.put(sn, new CashModInfo(sn, rs.getInt("discount_price"), rs.getInt("mark"), rs.getInt("showup") > 0, rs.getInt("itemid"), rs.getInt("priority"), rs.getInt("package") > 0, rs.getInt("period"), rs.getInt("gender"), rs.getInt("count"), rs.getInt("meso"), rs.getInt("unk_1"), rs.getInt("unk_2"), rs.getInt("unk_3"), rs.getInt("extra_flags")));
            }
            problems.forEach((problem, serials) -> LOG.log(System.Logger.Level.WARNING, "商城略過 " + serials.size()
                    + " 件新增的道具，" + problem + "：SN " + serials.subList(0, Math.min(10, serials.size()))));
            if (noPrice > 0) {
                LOG.log(System.Logger.Level.INFO, "商城略過 " + noPrice + " 件沒有定價的道具；要販售請先設定價格");
            }
        } catch (Exception e) {
            // ERROR: the map is left as far as the query got, so the cash items
            // it did not reach keep their unmodified price, flags and period.
            LOG.log(System.Logger.Level.ERROR, "Error loading cashshop_modified_items", e);
        }
    }

    public final CashItemInfo getItem(int sn) {
        final CashItemInfo stats = itemStats.get(Integer.valueOf(sn));
        final CashModInfo z = getModInfo(sn);
        if (z != null && z.showUp) {
            return z.toCItem(stats); //null doesnt matter
        }
        if (stats == null || !stats.onSale()) {
            return null;
        }
        //hmm
        return stats;
    }

    /** Null when the item is not a cash package. Loaded by {@link #loadPackages()}. */
    public final List<CashItemInfo> getPackageItems(int itemId) {
        if (!initialized) {
            initialize();
        }
        return itemPackage.get(itemId);
    }

    /**
     * Null when the serial has no row in cashshop_modified_items.
     *
     * <p>Reads only the map {@link #loadModInfo()} filled: this is called from
     * {@link CashItemInfo#onSale()} on the packet path, so it must not go near
     * the database. It could not usefully do so anyway - the old fallback query
     * here was already dead once {@code initialized} flipped true.
     */
    public final CashModInfo getModInfo(int sn) {
        return itemMods.get(sn);
    }

    public final Collection<CashModInfo> getAllModInfo() {
        if (!initialized) {
            initialize();
        }
        return itemMods.values();
    }

    /**
     * The modified items worth telling a client about, most important first:
     * rows that change an item before rows that only put it on sale (see
     * {@link #isOnlyPutOnSale}), hand-made rows before the ones
     * {@code CashShopDumper} generated, then by serial, so that whatever does not
     * fit into {@code MTSCSPacket.warpCS} is the same for everybody. A
     * row that is not shown, for an item that is not on sale in the WZ either,
     * changes nothing the player can see and is skipped.
     */
    public final List<CashModInfo> getModInfoForClient() {
        final List<CashModInfo> ret = new ArrayList<>();
        for (final CashModInfo mod : getAllModInfo()) {
            final CashItemInfo wz = getWzItem(mod.sn);
            if (mod.showUp || (wz != null && wz.onSale())) {
                ret.add(mod);
            }
        }
        ret.sort(Comparator.comparing(this::isOnlyPutOnSale)
                .thenComparing(CashModInfo::isDumped).thenComparingInt(mod -> mod.sn));
        return ret;
    }

    /** True for a row that tells the client nothing but "this item is on sale". */
    public final boolean isOnlyPutOnSale(final CashModInfo mod) {
        return mod.wireFlags(getWzItem(mod.sn)) == CashModInfo.FLAG_ON_SALE;
    }

    /**
     * Every serial of Commodity.img that is not for sale, in ascending order:
     * the exact complement of what {@link #getItem(int)} lets a player buy.
     */
    public final int[] getHiddenSerials() {
        if (!initialized) {
            initialize();
        }
        return itemStats.values().stream().filter(item -> !item.onSale()).mapToInt(CashItemInfo::getSN).sorted().toArray();
    }

    /** The item as Commodity.img has it, without cashshop_modified_items. */
    public final CashItemInfo getWzItem(final int sn) {
        return itemStats.get(sn);
    }

    public final int[] getBestItems() {
        return bestItems;
    }
}
