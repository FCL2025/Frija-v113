package tools.packet;

/**
 * Puts a damage value of up to 15 digits into the signed 32-bit field that
 * v113 has for it. Frija-TMSLauncher ({@code Hook/DamageCap.cpp}) uses the same
 * format after it has received the cap; change both or neither.
 *
 * <ul>
 * <li>less than 2^30: the damage itself, the same as in the original client</li>
 * <li>2^30 and more: bit 30, 5 bits exponent and 25 bits mantissa. Rounded down
 * by less than one part in 30 million</li>
 * <li>{@link #CAP}: exactly the cap, so a capped hit isn't rounded</li>
 * </ul>
 *
 * A code is never negative and a higher damage never has a lower code. The top
 * bit stays free for the critical hit flag.
 */
public final class DamageCode {

    public static final long MAX_VALUE = 999_999_999_999_999L;
    static final int CAP = 0x7FFFFFFF;
    private static final int FLAG = 1 << 30;
    private static final int MANTISSA_BITS = 25;
    private static final int MANTISSA_MASK = (1 << MANTISSA_BITS) - 1;
    private static final int EXPONENT_SHIFT = 5;

    private DamageCode() {
    }

    public static int encode(final long damage, final long cap) {
        if (damage < FLAG) {
            return (int) damage;
        }
        if (damage == cap) {
            return CAP;
        }
        final long value = Math.min(damage, MAX_VALUE);
        final int shift = Long.SIZE - 1 - Long.numberOfLeadingZeros(value) - MANTISSA_BITS;
        return FLAG | (shift - EXPONENT_SHIFT) << MANTISSA_BITS | (int) (value >>> shift) & MANTISSA_MASK;
    }

    /** Never more than {@link #MAX_VALUE}, whatever the client sends. */
    public static long decode(final int code, final long cap) {
        if (code < FLAG) {
            return code;
        }
        if (code == CAP) {
            return cap;
        }
        final long mantissa = code & MANTISSA_MASK | 1 << MANTISSA_BITS;
        return Math.min(mantissa << ((code ^ FLAG) >>> MANTISSA_BITS) + EXPONENT_SHIFT, MAX_VALUE);
    }
}
