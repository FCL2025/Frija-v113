package handling.cashshop.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import handling.cashshop.handler.CashShopOperation.GiftRequest;
import server.CashItemInfo;
import tools.data.input.ByteArrayByteStream;
import tools.data.input.GenericLittleEndianAccessor;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;
import tools.packet.MTSCSPacket;

class CashShopGiftTest {

    private static final CashItemInfo ITEM = new CashItemInfo(5000000, 1, 100, 10100000, 30, 2, true);
    private static final CashItemInfo PACKAGE = new CashItemInfo(9100000, 1, 100, 10100001, 30, 2, true);

    private GiftRequest readGift(String message) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        GenericLittleEndianWriter out = new GenericLittleEndianWriter(new BAOSByteOutputStream(bytes));
        out.writeMapleAsciiString("欄位");
        out.writeInt(ITEM.getSN());
        out.writeMapleAsciiString("收件人");
        out.writeMapleAsciiString(message);
        return GiftRequest.read(new GenericLittleEndianAccessor(new ByteArrayByteStream(bytes.toByteArray())));
    }

    @Test
    void v113GiftActionsAndMessageByteLimits() {
        assertTrue(CashShopOperation.isGiftAction(4));
        assertTrue(CashShopOperation.isGiftAction(31));
        assertTrue(CashShopOperation.isGiftAction(38));
        assertFalse(CashShopOperation.isGiftAction(30));
        assertEquals(new GiftRequest(ITEM.getSN(), "收件人", "好"), readGift("好"));
        assertEquals("a", readGift("a").message());
        assertEquals("好".repeat(36), readGift("好".repeat(36)).message());
        assertNull(readGift("").message());
        assertNull(readGift("好".repeat(36) + "a").message());
        assertEquals(0x55, MTSCSPacket.sendGift(100, ITEM.getId(), 1, "收件人", false).getBytes()[2] & 0xff);
        assertEquals(0x82, MTSCSPacket.sendGift(100, PACKAGE.getId(), 1, "收件人", true).getBytes()[2] & 0xff);
    }

    @Test
    void onlyCompletePackagesCanBeSent() {
        assertFalse(CashShopOperation.validGiftContents(false, null, null));
        assertTrue(CashShopOperation.validGiftContents(false, ITEM, null));
        assertTrue(CashShopOperation.validGiftContents(true, PACKAGE, List.of(ITEM)));
        assertFalse(CashShopOperation.validGiftContents(false, PACKAGE, List.of(ITEM)));
        assertFalse(CashShopOperation.validGiftContents(true, ITEM, null));
        assertFalse(CashShopOperation.validGiftContents(true, PACKAGE, null));
        assertFalse(CashShopOperation.validGiftContents(true, PACKAGE, List.of()));
        assertFalse(CashShopOperation.validGiftContents(true, PACKAGE, Arrays.asList(ITEM, null)));
    }
}
