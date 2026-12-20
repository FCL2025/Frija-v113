package tools.packet;

import tools.data.output.GenericLittleEndianWriter;

/**
 * Sends more HP and MP than the fields of v113 can hold. They have 16 bits, so they get
 * at most {@link #MAX_SHORT}, which a plain client still accepts, and the real
 * values go <b>behind</b> the last field of the packet, where the client never
 * reads. Frija-TMSLauncher ({@code Hook/MaxHp.cpp}) looks for them there. Nothing
 * may be written after it.
 *
 * <pre>
 * int HP        0 if the packet doesn't have it
 * int max HP    without equipment and buffs, 0 if the packet doesn't have it
 * int MP        the same for MP
 * int max MP
 * int {@link #MARK}
 * </pre>
 */
public final class HpTail {

    /**
     * The same value is in the launcher, change both or neither.
     */
    static final int MARK = 0xC8504D50;
    /**
     * The limit of the original client.
     */
    static final int MAX_SHORT = 30000;

    private HpTail() {
    }

    public static int toShort(final int value) {
        return Math.min(value, MAX_SHORT);
    }

    /**
     * The packet stays as it was if the fields are enough.
     */
    static void write(final GenericLittleEndianWriter writer, final int hp, final int maxHp, final int mp, final int maxMp) {
        if (hp <= MAX_SHORT && maxHp <= MAX_SHORT && mp <= MAX_SHORT && maxMp <= MAX_SHORT) {
            return;
        }
        writer.writeInt(hp);
        writer.writeInt(maxHp);
        writer.writeInt(mp);
        writer.writeInt(maxMp);
        writer.writeInt(MARK);
    }
}
