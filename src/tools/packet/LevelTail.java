package tools.packet;

import tools.Encodings;
import tools.data.output.GenericLittleEndianWriter;

/**
 * Sends a level above {@value #MAX_BYTE}. The fields of v113 have 8 bits, so
 * they get at most that, which a plain client still accepts, and
 * Frija-TMSLauncher ({@code Hook/MaxLevel.cpp}) looks for the real level in
 * another place. Up to {@value #MAX_BYTE} every packet stays as it was.
 *
 * <ul>
 * <li>{@link #write}: <b>behind</b> the last field of the packet, where the
 * client never reads: int level, int {@link #MARK}. Only {@link HpTail} may
 * come after it.
 * <li>{@link #writeName}: for the stats of a character, because one packet can
 * hold several of them. The name has 15 bytes and ends before the last two, so
 * the level is a short there.
 * </ul>
 */
public final class LevelTail {

    /** The same value is in the launcher, change both or neither. */
    static final int MARK = 0xC84C564C;
    static final int MAX_BYTE = 255;
    private static final int NAME_FIELD = 15;
    /** With the zero that ends it. */
    private static final int NAME_SPACE = NAME_FIELD - Short.BYTES;

    private LevelTail() {
    }

    public static int toByte(final int level) {
        return Math.min(level, MAX_BYTE);
    }

    static void write(final GenericLittleEndianWriter writer, final int level) {
        if (level > MAX_BYTE) {
            writer.writeInt(level);
            writer.writeInt(MARK);
        }
    }

    static void writeName(final GenericLittleEndianWriter writer, final String name, final int level) {
        // A name without space for it is only possible if it was changed in the database
        if (level > MAX_BYTE && name.getBytes(Encodings.BIG5).length < NAME_SPACE) {
            writer.writeAsciiString(name, NAME_SPACE);
            writer.writeShort(level);
        } else {
            writer.writeAsciiString(name, NAME_FIELD);
        }
    }
}
