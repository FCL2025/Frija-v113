package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import server.CashItemInfo.CashModInfo;

/**
 * Which fields of a cashshop_modified_items row go out in CS_OPEN. Every row
 * shares one packet of at most 65535 bytes, so a field the client already has
 * in its own Commodity.img is left out.
 */
class CashItemInfoTest {

    private static final int SN = 20000000;
    /** itemid 1002015, count 1, price 50, period 90, not on sale. */
    private static final CashItemInfo WZ = new CashItemInfo(1002015, 1, 50, SN, 90, 2, false);

    private static CashModInfo row(final int itemid, final int count, final int price, final int period, final int extraFlags) {
        return new CashModInfo(SN, price, -2, true, itemid, -1, false, period, -1, count, 0, 0, 0, 0, extraFlags);
    }

    @Test
    @DisplayName("a row that only puts the item on sale keeps just showUp and mark")
    void fieldsEqualToWzAreDropped() {
        assertEquals(0x400 | 0x800, row(1002015, 1, 50, 90, 0).wireFlags(WZ));
    }

    @Test
    @DisplayName("each field that differs from the WZ is still sent")
    void changedFieldsAreSent() {
        assertEquals(0xC00 | 0x1, row(1002016, 1, 50, 90, 0).wireFlags(WZ));
        assertEquals(0xC00 | 0x2, row(1002015, 3, 50, 90, 0).wireFlags(WZ));
        assertEquals(0xC00 | 0x4, row(1002015, 1, 15, 90, 0).wireFlags(WZ));
        assertEquals(0xC00 | 0x20, row(1002015, 1, 50, 30, 0).wireFlags(WZ));
    }

    @Test
    @DisplayName("extra_flags wins, and an item the WZ does not describe is sent whole")
    void nothingIsDroppedWhenAskedForOrUnknown() {
        assertEquals(0xC00 | 0x4, row(1002015, 1, 50, 90, 0x4).wireFlags(WZ));
        final CashModInfo row = row(1002015, 1, 50, 90, 0);
        assertEquals(row.flags, row.wireFlags(null));
        assertEquals(row.flags, row.wireFlags(new CashItemInfo(0, 1, 0, SN, 0, 2, false)));
    }

    @Test
    @DisplayName("CashShopDumper rows are told apart by mark 0 and priority 0")
    void dumpedRows() {
        assertTrue(new CashModInfo(SN, 50, 0, true, 0, 0, false, 0, 2, 0, 0, 0, 0, 0, 0).isDumped());
        assertFalse(row(0, 0, 50, 0, 0).isDumped());
    }
}
