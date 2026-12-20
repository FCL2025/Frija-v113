package server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import handling.SendPacketOpcode;
import java.io.IOException;
import java.io.StringReader;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.packet.CharacterPacket;

class DamageSkinTest {

    @Test
    @DisplayName("Libs/damageskins.txt has the skins of Effect2.wz")
    void list() {
        assertTrue(DamageSkin.exists(DamageSkin.NONE));
        assertTrue(DamageSkin.exists(319));
        assertEquals("藍焰動態傷害字型(Unit)", DamageSkin.getName(319));
        assertTrue(DamageSkin.exists(1641));
        assertFalse(DamageSkin.exists(151));
        assertFalse(DamageSkin.exists(1642));
        assertFalse(DamageSkin.exists(-1));
        assertEquals("", DamageSkin.getName(1642));
    }

    @Test
    @DisplayName("a line that isn't a skin doesn't lose the others")
    void parse() throws IOException {
        assertEquals(Map.of(5, "a b", 7, ""), DamageSkin.parse(new StringReader("# comment\n5 = a b \nx = y\n7 =\n")));
    }

    @Test
    @DisplayName("the packet that Hook/DamageSkin.cpp of the launcher reads")
    void packet() {
        assertEquals(0x7D02, SendPacketOpcode.DAMAGE_SKIN.getValue());
        assertArrayEquals(new byte[]{0x02, 0x7D, 0x04, 0x03, 0x02, 0x01, 0x3F, 0x01, 0, 0},
                CharacterPacket.damageSkin(0x01020304, 319).getBytes());
    }
}
