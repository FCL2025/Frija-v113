package server;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import handling.SendPacketOpcode;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.packet.CharacterPacket;

class ClientOptionsTest {

    @Test
    @DisplayName("a missing or unusable value is the default: only double jump is on")
    void defaults() {
        assertEquals(0b0001, ClientOptions.flags(key -> null));
        assertEquals(0b0001, ClientOptions.flags(key -> " "));
        assertEquals(0b0001, ClientOptions.flags(key -> "yes"));
    }

    @Test
    @DisplayName("every switch has its own bit, the same as Hook/ServerOptions.h of the launcher")
    void bits() {
        final Map<String, String> all = Map.of("tms.DoubleJump", "TRUE", "tms.NoMeleeSwing", " true ",
                "tms.NoActionLock", "true", "tms.PrimaryStatOnly", "True", "tms.SameSexMarriage", "true",
                "tms.NoSkillJobLimit", "true", "tms.NoCashGenderLimit", "true",
                "tms.AutoSkill", "true", "tms.JumpAttack", "true");
        assertEquals(0b111111111, ClientOptions.flags(all::get));
        assertEquals(0b0000, ClientOptions.flags(Map.of("tms.DoubleJump", "false")::get));
        assertEquals(0b0010, ClientOptions.flags(Map.of("tms.DoubleJump", "false", "tms.NoMeleeSwing", "true")::get));
        assertEquals(0b0101, ClientOptions.flags(Map.of("tms.NoActionLock", "true")::get));
        assertEquals(0b1001, ClientOptions.flags(Map.of("tms.PrimaryStatOnly", "true")::get));
        assertEquals(0b10001, ClientOptions.flags(Map.of("tms.SameSexMarriage", "true")::get));
        assertEquals(0b100001, ClientOptions.flags(Map.of("tms.NoSkillJobLimit", "true")::get));
        assertEquals(0b1000001, ClientOptions.flags(Map.of("tms.NoCashGenderLimit", "true")::get));
        assertEquals(0b10000001, ClientOptions.flags(Map.of("tms.AutoSkill", "true")::get));
        assertEquals(0b100000000, ClientOptions.flags(Map.of("tms.DoubleJump", "false", "tms.JumpAttack", "true")::get));
    }

    @Test
    @DisplayName("the packet that Hook/ServerOptions.cpp of the launcher reads")
    void packet() {
        assertEquals(0x7D03, SendPacketOpcode.CLIENT_OPTIONS.getValue());
        assertArrayEquals(new byte[]{0x03, 0x7D, 0x0B, 0, 0, 0}, CharacterPacket.clientOptions(0b1011).getBytes());
        assertArrayEquals(new byte[]{0x03, 0x7D, 0x01, 0x01, 0, 0}, CharacterPacket.clientOptions(0b100000001).getBytes());
    }
}
