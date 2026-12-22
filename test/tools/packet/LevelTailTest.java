package tools.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.util.function.Consumer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;

class LevelTailTest {

    private static byte[] bytes(final Consumer<GenericLittleEndianWriter> action) {
        final ByteArrayOutputStream stream = new ByteArrayOutputStream();
        action.accept(new GenericLittleEndianWriter(new BAOSByteOutputStream(stream)));
        return stream.toByteArray();
    }

    @Test
    @DisplayName("the field holds what a plain client accepts")
    void toByte() {
        assertEquals(200, LevelTail.toByte(200));
        assertEquals(255, LevelTail.toByte(255));
        assertEquals(255, LevelTail.toByte(256));
        assertEquals(255, LevelTail.toByte(999));
    }

    @Test
    @DisplayName("a level above 255 has the format that Hook/MaxLevel.cpp of the launcher reads")
    void tail() {
        assertEquals(0, bytes(w -> LevelTail.write(w, 0)).length);
        assertEquals(0, bytes(w -> LevelTail.write(w, 255)).length);
        assertArrayEquals(new byte[]{0x2C, 1, 0, 0, 0x4C, 0x56, 0x4C, (byte) 0xC8}, bytes(w -> LevelTail.write(w, 300)));
    }

    @Test
    @DisplayName("the name keeps its 15 bytes, with a level above 255 in the last two")
    void name() {
        assertArrayEquals(new byte[]{'a', 'b', 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
                bytes(w -> LevelTail.writeName(w, "ab", 255)));
        assertArrayEquals(new byte[]{'a', 'b', 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0x2C, 1},
                bytes(w -> LevelTail.writeName(w, "ab", 300)));
        assertEquals(15, bytes(w -> LevelTail.writeName(w, "中文名字六字", 300)).length);
        // No space for the zero that ends the name: it stays complete and the level is 255
        assertArrayEquals("abcdefghijklm\0\0".getBytes(), bytes(w -> LevelTail.writeName(w, "abcdefghijklm", 300)));
    }
}
