package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import client.inventory.IItem;
import client.inventory.Item;
import client.inventory.MapleInventoryType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import server.EquipEffects.Effect;

class EquipEffectsTest {

    @Test
    @DisplayName("the number of monsters is rounded half up")
    void monsters() {
        assertEquals(33, new Effect(11, 10).monsters(30));
        assertEquals(24, new Effect(11, 10).monsters(22)); // 24.2
        assertEquals(28, new Effect(11, 10).monsters(25)); // 27.5
        assertEquals(35, new Effect(15, 10).monsters(23)); // 34.5
        assertEquals(23, new Effect(10, 20).monsters(23));
    }

    @Test
    @DisplayName("the time between two respawns is divided by the speed")
    void interval() {
        assertEquals(9000, new Effect(20, 10).interval(9000));
        assertEquals(8182, new Effect(10, 11).interval(9000));
        assertEquals(6000, new Effect(10, 15).interval(9000));
        assertEquals(1800, new Effect(10, 50).interval(9000));
    }

    @Test
    @DisplayName("of several effects the highest of each kind counts")
    void highest() {
        assertEquals(new Effect(15, 20), new Effect(15, 10).max(new Effect(12, 20)));
    }

    @Test
    @DisplayName("a rate has one decimal")
    void tenths() {
        assertEquals(12, EquipEffects.tenths(new BigDecimal("1.2")));
        assertEquals(20, EquipEffects.tenths(new BigDecimal("2")));
        assertEquals(15, EquipEffects.tenths(new BigDecimal("1.50")));
        assertThrows(ArithmeticException.class, () -> EquipEffects.tenths(new BigDecimal("1.25")));
    }

    private static final int CAP = 1002140;
    private static final int LEAF = 4001126;

    /** The values that count with these items in the equipment, the inventory and the storage. */
    private static Set<String> found(final EquipEffects.Items<String> items, final Map<MapleInventoryType, List<IItem>> inventory,
            final Integer... storage) {
        final Set<String> out = new TreeSet<>();
        items.forEach(type -> inventory.getOrDefault(type, List.of()), Set.of(storage), out::add);
        return out;
    }

    private static List<IItem> one(final int id) {
        return List.of(new Item(id, (byte) 1, (short) 1));
    }

    @Test
    @DisplayName("equipment counts while worn, and elsewhere only if it is set to")
    void equipmentPlaces() {
        final EquipEffects.Items<String> worn = new EquipEffects.Items<>();
        worn.add(CAP, "cap", false, false);
        assertFalse(worn.isEmpty());
        assertFalse(worn.isCarried());
        assertEquals(Set.of("cap"), found(worn, Map.of(MapleInventoryType.EQUIPPED, one(CAP))));
        assertEquals(Set.of(), found(worn, Map.of(MapleInventoryType.EQUIP, one(CAP)), CAP));

        final EquipEffects.Items<String> bag = new EquipEffects.Items<>();
        bag.add(CAP, "cap", true, false);
        assertTrue(bag.isCarried());
        assertEquals(Set.of("cap"), found(bag, Map.of(MapleInventoryType.EQUIPPED, one(CAP))));
        assertEquals(Set.of("cap"), found(bag, Map.of(MapleInventoryType.EQUIP, one(CAP))));
        assertEquals(Set.of(), found(bag, Map.of(), CAP));
    }

    @Test
    @DisplayName("other items count in the inventory, in the storage or in both")
    void itemPlaces() {
        final Map<MapleInventoryType, List<IItem>> inventory = Map.of(MapleInventoryType.ETC, one(LEAF));
        final EquipEffects.Items<String> bag = new EquipEffects.Items<>();
        bag.add(LEAF, "leaf", true, false);
        assertEquals(Set.of("leaf"), found(bag, inventory));
        assertEquals(Set.of(), found(bag, Map.of(), LEAF));

        final EquipEffects.Items<String> storage = new EquipEffects.Items<>();
        storage.add(LEAF, "leaf", false, true);
        assertTrue(storage.isCarried());
        assertEquals(Set.of(), found(storage, inventory));
        assertEquals(Set.of("leaf"), found(storage, Map.of(), LEAF));

        final EquipEffects.Items<String> none = new EquipEffects.Items<>();
        none.add(LEAF, "leaf", false, false);
        assertTrue(none.isEmpty());
    }

    @Test
    @DisplayName("only skills that can be put on a key can be given")
    void usableSkills() {
        for (final int id : new int[]{1002, 4111006, 2301002, 1121000, 21001001, 9001001}) {
            assertNull(EquipEffects.unusable(id), String.valueOf(id));
        }
        // Passive, a step of a combo, Mu Lung, pyramid, hide
        for (final int id : new int[]{1000000, 4100000, 1120003, 21000002, 21120010, 1009, 1020, 9001004}) {
            assertNotNull(EquipEffects.unusable(id), String.valueOf(id));
        }
    }
}
