package handling.channel.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import handling.SendPacketOpcode;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 卷軸成功提升卡，以及專用卷軸用錯裝備時的說明。 */
class VegaScrollTest {

    private static final Map<Integer, String> NAMES = Map.of(
            1472089, "企鵝國王的黑守護拳套",
            1012011, "麋鹿的紅鼻子",
            1012012, "麋鹿的紅鼻子",
            1302119, "企鵝國王的彎刀",
            1312045, "企鵝國王的大斧",
            1322073, "企鵝國王的鐵釘錘");

    private static String message(final Integer... scrollReqs) {
        return InventoryHandler.scrollReqMessage(List.of(scrollReqs), NAMES::get);
    }

    @Test
    @DisplayName("the only opcode that CUIVega::OnPacket of v113 accepts")
    void opcode() {
        assertEquals(0x16C, SendPacketOpcode.VEGA_SCROLL.getValue());
    }

    @Test
    @DisplayName("the equipment a limited scroll is for")
    void limitedScroll() {
        assertEquals("此卷軸只能用在：企鵝國王的黑守護拳套", message(1472089));
        assertEquals("此卷軸只能用在：麋鹿的紅鼻子", message(1012011, 1012012));
        assertEquals("此卷軸只能用在：企鵝國王的彎刀、企鵝國王的大斧、企鵝國王的鐵釘錘 等裝備",
                message(1302119, 1312045, 1322073, 1472089));
    }

    @Test
    @DisplayName("equipment without a name in String.wz")
    void withoutName() {
        assertEquals("此卷軸只能用在指定的裝備。", message(1002918, 1002883));
    }
}
