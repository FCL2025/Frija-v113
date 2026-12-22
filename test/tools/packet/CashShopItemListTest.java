package tools.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.util.HexFormat;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import server.CashItemInfo;
import server.CashItemInfo.CashModInfo;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;

/** The bytes of the two item lists in CS_OPEN, in the order the v113 client reads them. */
class CashShopItemListTest {

    private static final int SN = 0x01020304;
    private static final CashItemInfo WZ = new CashItemInfo(1002015, 1, 50, SN, 90, 2, false, true);

    private static void assertBytes(final String hex, final java.util.function.Consumer<GenericLittleEndianWriter> body) {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        body.accept(new GenericLittleEndianWriter(new BAOSByteOutputStream(out)));
        assertArrayEquals(HexFormat.of().parseHex(hex.replace(" ", "")), out.toByteArray(),
                () -> HexFormat.ofDelimiter(" ").formatHex(out.toByteArray()));
    }

    @Test
    @DisplayName("hidden serials carry the top bit, behind the mark Hook.dll looks for")
    void hiddenList() {
        assertBytes("03000000 01000080 04030281 05030281",
                out -> CashShopItemList.writeHidden(out, new int[]{SN, SN + 1}));
        assertBytes("01000000 01000080", out -> CashShopItemList.writeHidden(out, new int[0]));
    }

    @Test
    @DisplayName("a row that only puts the item on sale is nine bytes")
    void onSaleOnly() {
        final CashModInfo row = new CashModInfo(SN, 50, 0, true, 0, 0, false, 90, 2, 0, 0, 0, 0, 0, 0);
        assertBytes("04030201 00040000 01", out -> CashShopItemList.writeItem(out, row, WZ, null));
    }

    @Test
    @DisplayName("priority goes before price and bonus")
    void priorityBeforePrice() {
        final CashModInfo row = new CashModInfo(SN, 0x11223344, -2, true, 0, 7, false, 90, 2, 0, 0, 2, 0, 0, 0);
        assertBytes("04030201 1C040000 07 44332211 01 01", out -> CashShopItemList.writeItem(out, row, WZ, null));
    }

    @Test
    @DisplayName("every field, in the order of CS_COMMODITY::DecodeModifiedData")
    void everyField() {
        final CashModInfo row = new CashModInfo(SN, 0x11, 3, true, 0x22, 5, true, 0x33, 1, 0x44, 0x55, 1, 2, 1, 0xE040);
        assertBytes("04030201 FFFF0100 22000000 4400 05 11000000 00 3300 00000000 55000000 01 01 01 03 00"
                + " 0000 0000 0000 01 04030201", out -> CashShopItemList.writeItem(out, row, null, List.of(WZ)));
    }

    @Test
    @DisplayName("rows that don't fit are split in order, no packet longer than allowed")
    void splitRows() {
        final byte[] a = new byte[10];
        final byte[] b = new byte[12];
        final byte[] c = new byte[1];
        final int header = CashShopItemList.ROW_PACKET_HEADER;
        assertEquals(List.of(), CashShopItemList.splitRows(List.of(), 100));
        assertEquals(List.of(List.of(a, b), List.of(c)), CashShopItemList.splitRows(List.of(a, b, c), header + 22));
        assertEquals(List.of(List.of(a), List.of(b, c)), CashShopItemList.splitRows(List.of(a, b, c), header + 21));
    }

    @Test
    @DisplayName("a packet of further rows starts with the rows before it and its own count")
    void rowPacket() {
        assertBytes("05000000 0200 0102 03",
                out -> CashShopItemList.writeRowPacket(out, 5, List.of(new byte[]{1, 2}, new byte[]{3})));
    }
}
