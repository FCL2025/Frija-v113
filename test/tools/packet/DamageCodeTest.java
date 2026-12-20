package tools.packet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** The 32-bit form of a damage value. Hook/DamageCap.cpp of the launcher gives the same codes. */
class DamageCodeTest {

    private static final long CAP = DamageCode.MAX_VALUE;

    @Test
    @DisplayName("below 2^30 a code is the damage itself")
    void plain() {
        for (final int v : new int[]{-5, 0, 1, 199999, 1073741823}) {
            assertEquals(v, DamageCode.encode(v, 199999));
            assertEquals(v, DamageCode.decode(v, 199999));
        }
    }

    @Test
    @DisplayName("the codes the launcher calculates")
    void sameAsLauncher() {
        assertEquals(0x40000000, DamageCode.encode(1073741824L, CAP));
        assertEquals(0x41FFFFFF, DamageCode.encode(2147483647L, CAP));
        assertEquals(0x42000000, DamageCode.encode(2147483648L, CAP));
        assertEquals(0x44540BE4, DamageCode.encode(5000000000L, CAP));
    }

    @Test
    @DisplayName("codes are positive, in order, and lose less than 1 in 30 million")
    void orderAndPrecision() {
        int previous = -1;
        for (long v = 0; v < CAP; v += 1 + v / 5003) {
            final int code = DamageCode.encode(v, CAP);
            final long back = DamageCode.decode(code, CAP);
            assertTrue(code >= previous, () -> "order");
            assertTrue(back <= v && (v - back) * 30_000_000.0 < Math.max(v, 1), () -> "precision");
            assertEquals(code, DamageCode.encode(back, CAP));
            previous = code;
        }
    }

    @Test
    @DisplayName("a capped hit is exact, also after the cap was changed")
    void cap() {
        assertEquals(0x7FFFFFFF, DamageCode.encode(CAP, CAP));
        assertEquals(CAP, DamageCode.decode(0x7FFFFFFF, CAP));
        assertEquals(3_000_000_001L, DamageCode.decode(DamageCode.encode(3_000_000_001L, 3_000_000_001L), 3_000_000_001L));
        assertEquals(199999, DamageCode.encode(199999, 199999));
    }

    @Test
    @DisplayName("a forged code can't exceed the maximum")
    void forged() {
        assertEquals(CAP, DamageCode.decode(0x7FFFFFFE, 199999));
    }
}
