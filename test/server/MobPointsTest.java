package server;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MobPointsTest {

    @Test
    @DisplayName("both ends of the range can be hit")
    void range() {
        assertEquals(10, MobPoints.amount(10, 20, 1, bound -> 0));
        assertEquals(20, MobPoints.amount(10, 20, 1, bound -> bound - 1));
        assertEquals(7, MobPoints.amount(7, 7, 1, bound -> 0));
        assertEquals(10, MobPoints.amount(20, 10, 1, bound -> 0));
    }

    @Test
    @DisplayName("the rate multiplies, and doesn't overflow")
    void rate() {
        assertEquals(30, MobPoints.amount(10, 10, 3, bound -> 0));
        assertEquals(15, MobPoints.amount(10, 10, 1.5, bound -> 0));
        assertEquals(Integer.MAX_VALUE, MobPoints.amount(1_000_000, 1_000_000, 100_000, bound -> 0));
    }

    @Test
    @DisplayName("only what fits below the daily limit is given, 0 is no limit")
    void limit() {
        assertEquals(50, MobPoints.allowed(50, 1_000, 0));
        assertEquals(50, MobPoints.allowed(50, 100, 200));
        assertEquals(20, MobPoints.allowed(50, 180, 200));
        assertEquals(0, MobPoints.allowed(50, 200, 200));
        // Lowered while the server runs
        assertEquals(0, MobPoints.allowed(50, 500, 200));
    }
}
