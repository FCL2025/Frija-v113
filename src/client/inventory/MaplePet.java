/*
 This file is part of the OdinMS Maple Story Server
 Copyright (C) 2008 ~ 2010 Patrick Huy <patrick.huy@frz.cc>
 Matthias Butz <matze@odinms.de>
 Jan Christian Meyer <vimes@odinms.de>

 This program is free software: you can redistribute it and/or modify
 it under the terms of the GNU Affero General Public License version 3
 as published by the Free Software Foundation. You may not use, modify
 or distribute this program under any other version of the
 GNU Affero General Public License.

 This program is distributed in the hope that it will be useful,
 but WITHOUT ANY WARRANTY; without even the implied warranty of
 MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 GNU Affero General Public License for more details.

 You should have received a copy of the GNU Affero General Public License
 along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package client.inventory;

import java.awt.Point;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import database.DatabaseConnection;
import server.MapleItemInformationProvider;
import server.movement.StaticLifeMovement;
import server.movement.LifeMovement;
import server.movement.LifeMovementFragment;

public class MaplePet {

    private static final System.Logger LOG = System.getLogger(MaplePet.class.getName());

    public static enum PetFlag {

        ITEM_PICKUP(0x01, 5190000, 5191000),
        EXPAND_PICKUP(0x02, 5190002, 5191002), //idk
        AUTO_PICKUP(0x04, 5190003, 5191003), //idk
        UNPICKABLE(0x08, 5190005, -1), // has a list of items to leave, see getIgnoredItems
        LEFTOVER_PICKUP(0x10, 5190004, 5191004), //idk
        HP_CHARGE(0x20, 5190001, 5191001),
        MP_CHARGE(0x40, 5190006, -1),
        PET_BUFF(0x80, -1, -1), //idk
        PET_DRAW(0x100, 5190007, -1), //nfs
        PET_DIALOGUE(0x200, 5190008, -1); //nfs

        private final int i, item, remove;

        private PetFlag(int i, int item, int remove) {
            this.i = i;
            this.item = item;
            this.remove = remove;
        }

        public final int getValue() {
            return i;
        }

        public final boolean check(int flag) {
            return (flag & i) == i;
        }

        public static final PetFlag getByAddId(final int itemId) {
            for (PetFlag flag : PetFlag.values()) {
                if (flag.item == itemId) {
                    return flag;
                }
            }
            return null;
        }

        public static final PetFlag getByDelId(final int itemId) {
            for (PetFlag flag : PetFlag.values()) {
                if (flag.remove == itemId) {
                    return flag;
                }
            }
            return null;
        }
    }

    /** Stands for mesos in {@link #getIgnoredItems}. */
    public static final int IGNORED_MESO = Integer.MAX_VALUE;
    /** The window of the client has no room for more. */
    public static final int MAX_IGNORED = 10;

    private String name;
    private int Fh = 0, stance = 0, uniqueid, petitemid, secondsLeft = 0;
    private Point pos;
    private byte fullness = 100, level = 1, summoned = 0;
    private short inventorypos = 0, closeness = 0, flags = 0;
    private boolean changed = false;
    private volatile List<Integer> ignoredItems = List.of();

    private MaplePet(final int petitemid, final int uniqueid) {
        this.petitemid = petitemid;
        this.uniqueid = uniqueid;
    }

    private MaplePet(final int petitemid, final int uniqueid, final short inventorypos) {
        this.petitemid = petitemid;
        this.uniqueid = uniqueid;
        this.inventorypos = inventorypos;
    }

    public static final MaplePet loadFromDb(final int itemid, final int petid, final short inventorypos) {
        try (Connection con = DatabaseConnection.getConnection(); // Get a connection to the database
                PreparedStatement ps = con.prepareStatement("SELECT * FROM pets WHERE petid = ?")) { // Get pet details..
            ps.setInt(1, petid);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }

                final MaplePet ret = new MaplePet(itemid, petid, inventorypos);
                ret.setName(rs.getString("name"));
                ret.setCloseness(rs.getShort("closeness"));
                ret.setLevel(rs.getByte("level"));
                ret.setFullness(rs.getByte("fullness"));
                ret.setSecondsLeft(rs.getInt("seconds"));
                ret.setFlags(rs.getShort("flags"));
                ret.setIgnoredItems(parseIgnored(rs.getString("ignored_items")));
                ret.changed = false;

                return ret;
            }
        } catch (SQLException ex) {
            // Was java.util.logging.Level.SEVERE with a null message; SEVERE is
            // what System.Logger's ERROR reaches JUL as, and the load is
            // abandoned (null), so ERROR is also the right level on its own.
            LOG.log(System.Logger.Level.ERROR, "Error loading pet " + petid + " from the database", ex);
            return null;
        }
    }

    public final void saveToDb() {
        if (!changed) {
            return;
        }
        try (Connection con = DatabaseConnection.getConnection();
                PreparedStatement ps = con.prepareStatement("UPDATE pets SET name = ?, level = ?, closeness = ?, fullness = ?, seconds = ?, flags = ?, ignored_items = ? WHERE petid = ?")) {
            ps.setString(1, name); // Set name
            ps.setByte(2, level); // Set Level
            ps.setShort(3, closeness); // Set Closeness
            ps.setByte(4, fullness); // Set Fullness
            ps.setInt(5, secondsLeft);
            ps.setShort(6, flags);
            ps.setString(7, formatIgnored(ignoredItems));
            ps.setInt(8, uniqueid); // Set ID
            ps.executeUpdate(); // Execute statement
            changed = false;
        } catch (final SQLException ex) {
            // ERROR: changed stays true and the pet's state never reached the row.
            LOG.log(System.Logger.Level.ERROR, "Error saving pet " + uniqueid + " to the database", ex);
        }
    }

    public static final MaplePet createPet(final int itemid, final int uniqueid) {
        MapleItemInformationProvider ii = MapleItemInformationProvider.getInstance();
        return createPet(itemid, ii.getName(itemid), 1, 0, 100, uniqueid, itemid == 5000054 ? 18000 : 0,ii.getPetFlagInfo(itemid));
    }

    public static final MaplePet createPet(int itemid, String name, int level, int closeness, int fullness, int uniqueid, int secondsLeft, short flag) {
        if (uniqueid <= -1) { //wah
            uniqueid = MapleInventoryIdentifier.getInstance();
        }
        try (Connection con = DatabaseConnection.getConnection(); // Commit to db first
                PreparedStatement pse = con.prepareStatement("INSERT INTO pets (petid, name, level, closeness, fullness, seconds, flags) VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            pse.setInt(1, uniqueid);
            pse.setString(2, name);
            pse.setByte(3, (byte) level);
            pse.setShort(4, (short) closeness);
            pse.setByte(5, (byte) fullness);
            pse.setInt(6, secondsLeft);
            pse.setShort(7, flag); //flags
            pse.executeUpdate();
        } catch (final SQLException ex) {
            // ERROR: the pet row was not written and createPet gives up.
            LOG.log(System.Logger.Level.ERROR, "Error creating pet " + uniqueid + " (item " + itemid + ")", ex);
            return null;
        }
        final MaplePet pet = new MaplePet(itemid, uniqueid);
        pet.setName(name);
        pet.setLevel(level);
        pet.setFullness(fullness);
        pet.setCloseness(closeness);
        pet.setFlags(flag);
        pet.setSecondsLeft(secondsLeft);

        return pet;
    }

    public final String getName() {
        return name;
    }

    public final void setName(final String name) {
        this.name = name;
        this.changed = true;
    }

    public final boolean getSummoned() {
        return summoned > 0;
    }

    public final byte getSummonedValue() {
        return summoned;
    }

    public final void setSummoned(final int summoned) {
        this.summoned = (byte) summoned;
    }

    public final short getInventoryPosition() {
        return inventorypos;
    }

    public final void setInventoryPosition(final short inventorypos) {
        this.inventorypos = inventorypos;
    }

    public int getUniqueId() {
        return uniqueid;
    }

    public final short getCloseness() {
        return closeness;
    }

    public final void setCloseness(final int closeness) {
        this.closeness = (short) closeness;
        this.changed = true;
    }

    public final byte getLevel() {
        return level;
    }

    public final void setLevel(final int level) {
        this.level = (byte) level;
        this.changed = true;
    }

    public final byte getFullness() {
        return fullness;
    }

    public final void setFullness(final int fullness) {
        this.fullness = (byte) fullness;
        this.changed = true;
    }

    public final short getFlags() {
        return flags;
    }

    public final void setFlags(final int fffh) {
        this.flags = (short) fffh;
        this.changed = true;
    }

    /** What the player doesn't want this pet to pick up, item ids and {@link #IGNORED_MESO}. */
    public List<Integer> getIgnoredItems() {
        return ignoredItems;
    }

    public final void setIgnoredItems(final List<Integer> items) {
        this.ignoredItems = List.copyOf(items);
        this.changed = true;
    }

    /** Whether this pet has learned to leave items and has to leave this one. */
    public boolean ignores(final int item) {
        return PetFlag.UNPICKABLE.check(flags) && ignoredItems.contains(item);
    }

    /** The column {@code ignored_items}. It can be edited by hand, so anything that is no id is skipped. */
    static List<Integer> parseIgnored(final String column) {
        final List<Integer> items = new ArrayList<>();
        for (final String part : column == null ? new String[0] : column.split(",")) {
            try {
                if (items.size() < MAX_IGNORED) {
                    items.add(Integer.valueOf(part.trim()));
                }
            } catch (final NumberFormatException e) {
                // Empty, or not an id
            }
        }
        return items;
    }

    static String formatIgnored(final List<Integer> items) {
        return items.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public final int getFh() {
        return Fh;
    }

    public final void setFh(final int Fh) {
        this.Fh = Fh;
    }

    public final Point getPos() {
        return pos;
    }

    public final void setPos(final Point pos) {
        this.pos = pos;
    }

    public final int getStance() {
        return stance;
    }

    public final void setStance(final int stance) {
        this.stance = stance;
    }

    public final int getPetItemId() {
        return petitemid;
    }

    public final boolean canConsume(final int itemId) {
        final MapleItemInformationProvider mii = MapleItemInformationProvider.getInstance();
        for (final int petId : mii.petsCanConsume(itemId)) {
            if (petId == petitemid) {
                return true;
            }
        }
        return false;
    }

    public final void updatePosition(final List<LifeMovementFragment> movement) {
        for (final LifeMovementFragment move : movement) {
            if (move instanceof LifeMovement) {
                if (move instanceof StaticLifeMovement) {
                    setPos(((LifeMovement) move).getPosition());
                }
                setStance(((LifeMovement) move).getNewstate());
            }
        }
    }

    public final int getSecondsLeft() {
        return secondsLeft;
    }

    public final void setSecondsLeft(int sl) {
        this.secondsLeft = sl;
        this.changed = true;
    }
}
