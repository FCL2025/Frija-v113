package tools.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;

class HpTailTest {

    private static byte[] tail(final int hp, final int maxHp) {
        final ByteArrayOutputStream stream = new ByteArrayOutputStream();
        HpTail.write(new GenericLittleEndianWriter(new BAOSByteOutputStream(stream)), hp, maxHp);
        return stream.toByteArray();
    }

    @Test
    @DisplayName("a packet with up to 30000 HP stays as it was")
    void plain() {
        assertEquals(0, tail(0, 0).length);
        assertEquals(0, tail(30000, 30000).length);
    }

    @Test
    @DisplayName("more HP has the format that Hook/MaxHp.cpp of the launcher reads")
    void format() {
        assertArrayEquals(new byte[]{0, 0, 1, 0, 0x3F, 0x42, 0x0F, 0, 0x48, 0x4D, 0x50, (byte) 0xC8}, tail(65536, 999999));
        assertEquals(12, tail(30001, 0).length);
        assertEquals(12, tail(0, 30001).length);
    }

    @Test
    @DisplayName("the field holds what a plain client accepts")
    void toShort() {
        assertEquals(0, HpTail.toShort(0));
        assertEquals(30000, HpTail.toShort(30000));
        assertEquals(30000, HpTail.toShort(32768));
        assertEquals(30000, HpTail.toShort(999999));
    }
}
