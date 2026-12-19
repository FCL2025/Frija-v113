package server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import server.CashItemInfo.CashModInfo;

/**
 * Which fields of a cashshop_modified_items row go out in CS_OPEN. Every row
 * shares one packet of at most 65531 bytes, so a field the client already has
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
    @DisplayName("a row that only puts the item on sale keeps just showUp")
    void fieldsEqualToWzAreDropped() {
        assertEquals(CashModInfo.FLAG_ON_SALE, row(1002015, 1, 50, 90, 0).wireFlags(WZ));
    }

    @Test
    @DisplayName("each field that differs from the WZ is still sent")
    void changedFieldsAreSent() {
        assertEquals(0x400 | 0x1, row(1002016, 1, 50, 90, 0).wireFlags(WZ));
        assertEquals(0x400 | 0x2, row(1002015, 3, 50, 90, 0).wireFlags(WZ));
        assertEquals(0x400 | 0x4, row(1002015, 1, 15, 90, 0).wireFlags(WZ));
        assertEquals(0x400 | 0x20, row(1002015, 1, 50, 30, 0).wireFlags(WZ));
    }

    @Test
    @DisplayName("extra_flags wins, and an item the WZ does not describe is sent whole")
    void nothingIsDroppedWhenAskedForOrUnknown() {
        assertEquals(0x400 | 0x4, row(1002015, 1, 50, 90, 0x4).wireFlags(WZ));
        final CashModInfo row = row(1002015, 1, 50, 90, 0);
        assertEquals(row.flags, row.wireFlags(null));
        assertEquals(row.flags, row.wireFlags(new CashItemInfo(0, 1, 0, SN, 0, 2, false)));
    }

    @Test
    @DisplayName("a mark is sent unless it is negative, the client's own default")
    void mark() {
        final CashItemInfo wz = new CashItemInfo(1002015, 1, 50, SN, 90, 2, false, true);
        assertEquals(0x400 | 0x800, new CashModInfo(SN, 50, 2, true, 0, -1, false, 90, -1, 1, 0, 0, 0, 0, 0).wireFlags(wz));
        assertEquals(0x400 | 0x800, new CashModInfo(SN, 50, 0, true, 0, -1, false, 90, -1, 1, 0, 0, 0, 0, 0).wireFlags(wz));
        assertEquals(0x400, new CashModInfo(SN, 50, -1, true, 0, -1, false, 90, -1, 1, 0, 0, 0, 0, 0).wireFlags(wz));
    }

    @Test
    @DisplayName("a gender is dropped only when Commodity.img states the same one")
    void gender() {
        final CashModInfo row = new CashModInfo(SN, 50, -2, true, 0, -1, false, 90, 2, 1, 0, 0, 0, 0, 0);
        assertEquals(0x400, row.wireFlags(new CashItemInfo(1002015, 1, 50, SN, 90, 2, false, true)));
        assertEquals(0x400 | 0x200, row.wireFlags(new CashItemInfo(1002015, 1, 50, SN, 90, 2, false, false)));
        assertEquals(0x400 | 0x200, row.wireFlags(new CashItemInfo(1002015, 1, 50, SN, 90, 1, false, true)));
    }

    @Test
    @DisplayName("a CashShopDumper row only puts the item on sale, until its price is changed")
    void dumpedRowIsOnlyOnSale() {
        final CashItemInfo wz = new CashItemInfo(1002015, 1, 50, SN, 90, 2, false, true);
        assertEquals(0x400, new CashModInfo(SN, 50, 0, true, 0, 0, false, 90, 2, 0, 0, 0, 0, 0, 0).wireFlags(wz));
        assertEquals(0x400 | 0x4, new CashModInfo(SN, 10, 0, true, 0, 0, false, 90, 2, 0, 0, 0, 0, 0, 0).wireFlags(wz));
    }

    @Test
    @DisplayName("CashShopDumper rows are told apart by mark 0 and priority 0")
    void dumpedRows() {
        assertTrue(new CashModInfo(SN, 50, 0, true, 0, 0, false, 0, 2, 0, 0, 0, 0, 0, 0).isDumped());
        assertFalse(row(0, 0, 50, 0, 0).isDumped());
    }

    @Test
    @DisplayName("an item is only sold for a price; an event item needs one of its own")
    void hasPrice() {
        assertTrue(CashModInfo.hasPrice(70000000, 0, 162));
        assertTrue(CashModInfo.hasPrice(50300112, 10, 0));
        assertFalse(CashModInfo.hasPrice(50300112, 0, 0));
        assertFalse(CashModInfo.hasPrice(80000358, 0, 1));
        assertTrue(CashModInfo.hasPrice(80000358, 5, 1));
        assertTrue(CashModInfo.hasPrice(79999999, 0, 1));
        assertTrue(CashModInfo.hasPrice(90000000, 0, 1));
    }
}
