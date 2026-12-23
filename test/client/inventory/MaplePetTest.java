package client.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MaplePetTest {

    @Test
    @DisplayName("the ignore list survives the database")
    void ignoredItems() {
        final List<Integer> items = List.of(4000000, MaplePet.IGNORED_MESO, 2000000);
        assertEquals("4000000,2147483647,2000000", MaplePet.formatIgnored(items));
        assertEquals(items, MaplePet.parseIgnored(MaplePet.formatIgnored(items)));
        assertEquals("", MaplePet.formatIgnored(List.of()));
        assertEquals(List.of(), MaplePet.parseIgnored(""));
        assertEquals(List.of(), MaplePet.parseIgnored(null));
    }

    @Test
    @DisplayName("a column edited by hand doesn't break the pet")
    void editedByHand() {
        assertEquals(List.of(4000000, 4000001), MaplePet.parseIgnored(" 4000000,,x, 4000001,99999999999"));
        assertEquals(MaplePet.MAX_IGNORED, MaplePet.parseIgnored("1,2,3,4,5,6,7,8,9,10,11,12").size());
    }

    @Test
    @DisplayName("the longest list fits the column")
    void longest() {
        final List<Integer> items = java.util.Collections.nCopies(MaplePet.MAX_IGNORED, Integer.MIN_VALUE);
        assertEquals(119, MaplePet.formatIgnored(items).length());
    }
}
