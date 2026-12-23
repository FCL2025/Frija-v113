package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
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
