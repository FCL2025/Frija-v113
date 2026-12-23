package constants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The pure functions out of MapConstants.
 *
 * <p>Only the view-range constant is arithmetic; the map-id predicates are
 * switch tables over ids this fork's WZ data may or may not carry, so they are
 * left to the running server.
 */
class MapConstantsTest {

    @Test
    @DisplayName("maxViewRangeSq covers the whole screen at the largest client resolution")
    void maxViewRangeSq() {
        // With the camera stopped at the edge of the map, the far corner of the screen
        // is one whole screen away from the player. 3840x2160 is the largest entry of
        // the resolution list in Frija-TMSLauncher (Hook/Resolution.cpp).
        assertEquals(3840 * 3840 + 2160 * 2160, MapConstants.maxViewRangeSq());
    }

    @Test
    @DisplayName("isField accepts training maps and refuses dungeons, events and other special maps")
    void isField() {
        // id, fieldType, timeLimit, fieldLimit as in Map.wz
        assertTrue(MapConstants.isField(100010000, 0, -1, 0));
        assertTrue(MapConstants.isField(211042100, 0, -1, 64)); // 試煉洞窟Ⅱ, has a forcedReturn
        assertFalse(MapConstants.isField(103000800, 0, -1, 270460)); // party quest
        assertFalse(MapConstants.isField(100020100, 6, 600, 271450)); // mini dungeon
        assertFalse(MapConstants.isField(240020101, 0, -1, 120)); // boss room
        assertFalse(MapConstants.isField(108000200, 0, -1, 0)); // second job test
        assertFalse(MapConstants.isField(749050100, 0, -1, 320254)); // event
        assertFalse(MapConstants.isField(926010100, 0, -1, 0)); // pyramid
        assertFalse(MapConstants.isField(980000101, 0, -1, 0)); // Monster Carnival
    }
}
