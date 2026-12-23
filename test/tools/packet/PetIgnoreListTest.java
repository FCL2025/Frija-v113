package tools.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import client.inventory.MaplePet;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PetIgnoreListTest {

    /** Without the opcode, which comes from send.ini. */
    private static byte[] body(final List<Integer> items) {
        final byte[] packet = PetPacket.petIgnoreList(0x01020304, (byte) 2, 0x0A0B0C0D, items).getBytes();
        return Arrays.copyOfRange(packet, 2, packet.length);
    }

    @Test
    @DisplayName("the ignore list of a pet has the format the client reads at 0x0070A174")
    void format() {
        assertArrayEquals(new byte[]{4, 3, 2, 1, 2, 0x0D, 0x0C, 0x0B, 0x0A, 0, 0, 0, 0, 2,
            0, 0x09, 0x3D, 0, -1, -1, -1, 0x7F}, body(List.of(4000000, MaplePet.IGNORED_MESO)));
        assertArrayEquals(new byte[]{4, 3, 2, 1, 2, 0x0D, 0x0C, 0x0B, 0x0A, 0, 0, 0, 0, 0}, body(List.of()));
    }
}
