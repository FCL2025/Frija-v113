package server;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import constants.ItemConstants;
import client.inventory.ItemLoader;
import client.inventory.IItem;
import client.MapleClient;
import client.inventory.MapleInventoryType;
import database.DatabaseConnection;
import database.DatabaseException;
import java.util.EnumMap;
import tools.Pair;
import tools.packet.InventoryPacket;

public class MapleStorage {

    private static final System.Logger LOG = System.getLogger(MapleStorage.class.getName());

    /** The most slots the cash shop sells for a storage. */
    public static final byte MAX_SLOTS = 48;

    private int id;
    private int accountId;
    private List<IItem> items;
    /** For {@link EquipEffects}, whose timers look at the storage while the player uses it. */
    private volatile Set<Integer> itemIds = Set.of();
    private int meso;
    private byte slots;
    private boolean changed = false;
    private Map<MapleInventoryType, List<IItem>> typeItems = new EnumMap<>(MapleInventoryType.class);

    private MapleStorage(int id, byte slots, int meso, int accountId) {
        this.id = id;
        this.slots = slots;
        this.items = new LinkedList<>();
        this.meso = meso;
        this.accountId = accountId;
    }

    public static int create(int id) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
                PreparedStatement ps = con.prepareStatement("INSERT INTO storages (accountid, slots, meso) VALUES (?, ?, ?)", DatabaseConnection.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, id);
            ps.setInt(2, 4);
            ps.setInt(3, 0);
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            }
            throw new DatabaseException("Inserting char failed.");
        }
    }

    /**
     * Gives the account's storage every slot, for a new character
     * ({@code tms.NewCharFullSlots}). The storage belongs to the account, so it
     * usually exists already; a new account gets it here instead of at the
     * first login of the character. Runs in the caller's transaction.
     */
    public static void openAllSlots(final Connection con, final int accountId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("UPDATE storages SET slots = ? WHERE accountid = ? AND slots < ?")) {
            ps.setInt(1, MAX_SLOTS);
            ps.setInt(2, accountId);
            ps.setInt(3, MAX_SLOTS);
            ps.executeUpdate();
        }
        try (PreparedStatement ps = con.prepareStatement("INSERT INTO storages (accountid, slots, meso) "
                + "SELECT ?, ?, 0 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM storages WHERE accountid = ?)")) {
            ps.setInt(1, accountId);
            ps.setInt(2, MAX_SLOTS);
            ps.setInt(3, accountId);
            ps.executeUpdate();
        }
    }

    public static MapleStorage loadStorage(int id) {
        MapleStorage ret = null;
        int storeId;
        try (Connection con = DatabaseConnection.getConnection();
                PreparedStatement ps = con.prepareStatement("SELECT * FROM storages WHERE accountid = ?")) {
            ps.setInt(1, id);
            boolean found;
            try (ResultSet rs = ps.executeQuery()) {
                found = rs.next();
                if (found) {
                    storeId = rs.getInt("storageid");
                    ret = new MapleStorage(storeId, rs.getByte("slots"), rs.getInt("meso"), id);
                } else {
                    storeId = create(id);
                    ret = new MapleStorage(storeId, (byte) 4, 0, id);
                }
            }
            if (found) {
                for (Pair<IItem, MapleInventoryType> mit : ItemLoader.STORAGE.loadItems(false, id).values()) {
                    ret.items.add(mit.getLeft());
                }
                ret.updateItemIds();
            }
        } catch (SQLException ex) {
            // ERROR, and terse on purpose: this one only ever concatenated the
            // exception. The storage comes back empty or half-filled.
            LOG.log(System.Logger.Level.ERROR, "Error loading storage" + ex);
        }
        return ret;
    }

    public void saveToDB() {
        if (!changed) {
            return;
        }
        try (Connection con = DatabaseConnection.getConnection();
                PreparedStatement ps = con.prepareStatement("UPDATE storages SET slots = ?, meso = ? WHERE storageid = ?")) {

            ps.setInt(1, slots);
            ps.setInt(2, meso);
            ps.setInt(3, id);
            ps.executeUpdate();

            List<Pair<IItem, MapleInventoryType>> listing = new ArrayList<>();
            for (final IItem item : items) {
                listing.add(new Pair<>(item, ItemConstants.getInventoryType(item.getItemId())));
            }
            ItemLoader.STORAGE.saveItems(listing, accountId);
        } catch (SQLException ex) {
            // ERROR, and terse on purpose: this one only ever concatenated the
            // exception. changed stays true and the storage never reached the row.
            LOG.log(System.Logger.Level.ERROR, "Error saving storage" + ex);
        }
    }

    public IItem takeOut(byte slot) {
        if (slot >= items.size() || slot < 0) {
            return null;
        }
        changed = true;
        IItem ret = items.remove(slot);
        updateItemIds();
        MapleInventoryType type = ItemConstants.getInventoryType(ret.getItemId());
        typeItems.put(type, new ArrayList<>(filterItems(type)));
        return ret;
    }

    public void store(IItem item) {
        changed = true;
        items.add(item);
        updateItemIds();
        MapleInventoryType type = ItemConstants.getInventoryType(item.getItemId());
        typeItems.put(type, new ArrayList<>(filterItems(type)));
    }

    public List<IItem> getItems() {
        return Collections.unmodifiableList(items);
    }

    /** What is in the storage, readable on every thread. */
    public Set<Integer> getItemIds() {
        return itemIds;
    }

    private void updateItemIds() {
        itemIds = items.stream().map(IItem::getItemId).collect(Collectors.toUnmodifiableSet());
    }

    private List<IItem> filterItems(MapleInventoryType type) {
        List<IItem> ret = new LinkedList<>();

        for (IItem item : items) {
            if (ItemConstants.getInventoryType(item.getItemId()) == type) {
                ret.add(item);
            }
        }
        return ret;
    }

    public byte getSlot(MapleInventoryType type, byte slot) {
        byte ret = 0;
        final List<IItem> it = typeItems.get(type);
        if (slot >= it.size() || slot < 0) {
            return -1;
        }
        for (IItem item : items) {
            if (item == it.get(slot)) {
                return ret;
            }
            ret++;
        }
        return -1;
    }

    public void sendStorage(MapleClient c, int npcId) {
        // sort by inventorytype to avoid confusion
        Collections.sort(items, (o1, o2) -> {
            if (ItemConstants.getInventoryType(o1.getItemId()).getType() < ItemConstants.getInventoryType(o2.getItemId()).getType()) {
                return -1;
            } else if (ItemConstants.getInventoryType(o1.getItemId()) == ItemConstants.getInventoryType(o2.getItemId())) {
                return 0;
            } else {
                return 1;
            }
        });
        for (MapleInventoryType type : MapleInventoryType.values()) {
            typeItems.put(type, new ArrayList<>(items));
        }
        c.send(InventoryPacket.getStorage(npcId, slots, items, meso));
    }

    public void sendStored(MapleClient c, MapleInventoryType type) {
        c.send(InventoryPacket.storeStorage(slots, type, typeItems.get(type)));
    }

    public void sendTakenOut(MapleClient c, MapleInventoryType type) {
        c.send(InventoryPacket.takeOutStorage(slots, type, typeItems.get(type)));
    }

    public int getMeso() {
        return meso;
    }

    public IItem findById(int itemId) {
        for (IItem item : items) {
            if (item.getItemId() == itemId) {
                return item;
            }
        }
        return null;
    }

    public void setMeso(int meso) {
        if (meso < 0) {
            return;
        }
        changed = true;
        this.meso = meso;
    }

    public void sendMeso(MapleClient c) {
        c.send(InventoryPacket.mesoStorage(slots, meso));
    }

    public boolean isFull() {
        return items.size() >= slots;
    }

    public int getSlots() {
        return slots;
    }

    public void increaseSlots(byte gain) {
        changed = true;
        this.slots += gain;
    }

    public void setSlots(byte set) {
        changed = true;
        this.slots = set;
    }

    public void close() {
        typeItems.clear();
    }
}
