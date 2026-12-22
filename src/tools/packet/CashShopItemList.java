package tools.packet;

import java.util.ArrayList;
import java.util.List;

import server.CashItemInfo;
import server.CashItemInfo.CashModInfo;
import tools.data.output.GenericLittleEndianWriter;

/**
 * The two item lists at the front of the shop part of CS_OPEN, the way the v113
 * client reads them in CWvsContext::SetSaleInfo (0xA4252F).
 *
 * <p>The client starts from its own Commodity.img every time and applies both
 * lists on top, so nothing carries over from an earlier packet. Rows that do not
 * fit travel ahead in CS_ITEM_ROWS packets ({@link #writeRowPacket}), which
 * Hook.dll keeps and hands to the client together with the rows of CS_OPEN.
 *
 * <p>Separate from {@link MTSCSPacket} so that it can be tested: this class
 * writes through {@link GenericLittleEndianWriter} and needs no server.
 */
public final class CashShopItemList {

    /**
     * Set on every entry of the hidden list. No commodity has a serial like
     * this, which is the point: see {@link #writeHidden}.
     */
    static final int HIDDEN_FLAG = 0x80000000;
    /**
     * First entry of the hidden list. Hook.dll only acts on a list that starts
     * with it; {@code Hook/CashShop.cpp} in Frija-TMSLauncher has the same value.
     */
    static final int HIDDEN_MARK = HIDDEN_FLAG | 1;

    private CashShopItemList() {
    }

    /**
     * Tells Hook.dll which items are not for sale; it puts every other item of
     * the client's Commodity.img on sale. That replaces one row per item on
     * sale with four bytes per item that is not.
     *
     * <p>It travels in the client's own "not for sale" list, but with the top
     * bit of every serial set. The client removes the serials of that list from
     * its item table and then ends itself if a package contains a removed one,
     * which 35 of the hidden items would cause. A serial with the top bit set
     * matches nothing, so a client without the new Hook.dll ignores the list.
     */
    public static void writeHidden(final GenericLittleEndianWriter out, final int[] serials) {
        out.writeInt(serials.length + 1);
        out.writeInt(HIDDEN_MARK);
        for (final int sn : serials) {
            out.writeInt(sn | HIDDEN_FLAG);
        }
    }

    /** Bytes in front of the rows of a CS_ITEM_ROWS packet, opcode included. */
    static final int ROW_PACKET_HEADER = 2 + 4 + 2;

    /** Splits rows, in order, into packets of at most {@code maxLength} bytes. */
    static List<List<byte[]>> splitRows(final List<byte[]> rows, final int maxLength) {
        final List<List<byte[]>> packets = new ArrayList<>();
        int length = 0;
        for (final byte[] row : rows) {
            if (packets.isEmpty() || length + row.length > maxLength) {
                packets.add(new ArrayList<>());
                length = ROW_PACKET_HEADER;
            }
            packets.getLast().add(row);
            length += row.length;
        }
        return packets;
    }

    /**
     * The body of one CS_ITEM_ROWS packet. {@code before} is the number of rows
     * in the packets ahead of it, so that Hook.dll starts over at 0 and notices
     * a missing one; {@code Hook/CashShop.cpp} reads the same format.
     */
    static void writeRowPacket(final GenericLittleEndianWriter out, final int before, final List<byte[]> rows) {
        out.writeInt(before);
        out.writeShort(rows.size());
        for (final byte[] row : rows) {
            out.write(row);
        }
    }

    /**
     * One modified item: CS_COMMODITY::DecodeModifiedData (0x48328B). The order
     * of the fields is not the order of their flags: priority (0x10) comes
     * before price (0x4) and bonus (0x8).
     *
     * @param wz the item as Commodity.img has it, or null
     * @param pack the contents if it is a package, or null
     */
    public static void writeItem(final GenericLittleEndianWriter out, final CashModInfo item,
            final CashItemInfo wz, final List<CashItemInfo> pack) {
        final int flags = item.wireFlags(wz);
        out.writeInt(item.sn);
        out.writeInt(flags);
        if ((flags & 0x1) != 0) {
            out.writeInt(item.itemid);
        }
        if ((flags & 0x2) != 0) {
            out.writeShort(item.count);
        }
        if ((flags & 0x10) != 0) {
            out.write(item.priority);
        }
        if ((flags & 0x4) != 0) {
            out.writeInt(item.discountPrice);
        }
        if ((flags & 0x8) != 0) {
            out.write(item.unk_1 - 1);
        }
        if ((flags & 0x20) != 0) {
            out.writeShort(item.period);
        }
        if ((flags & 0x40) != 0) {
            out.writeInt(0);
        }
        if ((flags & 0x80) != 0) {
            out.writeInt(item.meso);
        }
        if ((flags & 0x100) != 0) {
            out.write(item.unk_2 - 1);
        }
        if ((flags & 0x200) != 0) {
            out.write(item.gender);
        }
        if ((flags & 0x400) != 0) {
            out.write(item.showUp ? 1 : 0);
        }
        if ((flags & 0x800) != 0) {
            out.write(item.mark);
        }
        if ((flags & 0x1000) != 0) {
            out.write(item.unk_3 - 1);
        }
        if ((flags & 0x2000) != 0) {
            out.writeShort(0);
        }
        if ((flags & 0x4000) != 0) {
            out.writeShort(0);
        }
        if ((flags & 0x8000) != 0) {
            out.writeShort(0);
        }
        if ((flags & 0x10000) != 0) {
            if (pack == null) {
                out.write(0);
            } else {
                out.write(pack.size());
                for (final CashItemInfo content : pack) {
                    out.writeInt(content.getSN());
                }
            }
        }
    }
}
