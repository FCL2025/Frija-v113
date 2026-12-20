package client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 客戶端以位元辨認加持，和別的加持共用位元就會顯示成別的效果。 */
class MapleBuffStatTest {

    @Test
    @DisplayName("wind walk and element reset have the bits of the client")
    void clientBits() {
        assertEquals(0x100000000L, MapleBuffStat.WIND_WALK.getValue());
        assertTrue(MapleBuffStat.WIND_WALK.isFirst());
        assertEquals(0x80000000L, MapleBuffStat.ELEMENT_RESET.getValue());
        assertFalse(MapleBuffStat.ELEMENT_RESET.isFirst());
    }

    @Test
    @DisplayName("no other buff shares their bit")
    void unique() {
        for (final MapleBuffStat mine : new MapleBuffStat[]{MapleBuffStat.WIND_WALK, MapleBuffStat.ELEMENT_RESET}) {
            for (final MapleBuffStat other : MapleBuffStat.values()) {
                if (other != mine && other.isFirst() == mine.isFirst()) {
                    assertEquals(0, other.getValue() & mine.getValue(), mine + " and " + other);
                }
            }
        }
    }
}
