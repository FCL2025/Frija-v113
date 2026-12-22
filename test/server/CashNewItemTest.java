package server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import server.CashItemInfo.CashModInfo;

/** Items of cashshop_modified_items whose serial Commodity.img does not have. */
class CashNewItemTest {

    private static final int SN = 20090000;

    @Test
    @DisplayName("the panel's defaults become real values, and every field is sent")
    void defaults() {
        final CashModInfo row = CashNewItem.row(SN, 500, -2, 1002999, -1, 0, -1, 0, 0, 0, 0, 0);
        assertEquals(0xFFFF, row.wireFlags(null));
        assertEquals(1, row.count);
        assertEquals(2, row.gender);
        assertEquals(0, row.priority);
        assertEquals(-1, row.mark);
        assertEquals(1, row.unk_1); // sent as 0, "no bonus"

        final CashItemInfo item = row.toCItem(null);
        assertEquals(1002999, item.getId());
        assertEquals(1, item.getCount());
        assertEquals(500, item.getPrice());
        assertEquals(0, item.getPeriod());
        assertEquals(SN, item.getSN());
    }

    @Test
    @DisplayName("values that are set are kept")
    void values() {
        final CashModInfo row = CashNewItem.row(SN, 500, 2, 1002999, 9, 90, 1, 3, 0, 2, 0, 0);
        assertEquals(2, row.mark);
        assertEquals(9, row.priority);
        assertEquals(90, row.period);
        assertEquals(1, row.gender);
        assertEquals(3, row.count);
        assertEquals(2, row.unk_1);
    }
}
