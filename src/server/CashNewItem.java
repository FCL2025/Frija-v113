package server;

import server.CashItemInfo.CashModInfo;

/**
 * Rows of cashshop_modified_items whose serial Commodity.img does not have, i.e.
 * items the server adds to the shop. {@link CashItemFactory#newItemProblem}
 * decides which ones the client can show.
 */
final class CashNewItem {

    private CashNewItem() {
    }

    /**
     * The client allocates an item it has no original for without clearing it, so
     * every field must be sent (0xFFFF) and needs a real value: the table's
     * "keep the original" does not exist here.
     */
    static CashModInfo row(final int sn, final int price, final int mark, final int itemid, final int priority,
            final int period, final int gender, final int count, final int meso, final int unk_1, final int unk_2, final int unk_3) {
        return new CashModInfo(sn, price, Math.max(mark, -1), true, itemid, Math.max(priority, 0), false, Math.max(period, 0),
                gender < 0 ? 2 : gender, Math.max(count, 1), Math.max(meso, 0),
                Math.max(unk_1, 1), Math.max(unk_2, 1), Math.max(unk_3, 1), 0xFFFF);
    }
}
