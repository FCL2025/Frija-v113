package constants;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
