package server.maps;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class MonsterDropChanceTest {

    @Test
    void highDropRateSaturatesInsteadOfWrappingNegative() {
        assertEquals(Integer.MAX_VALUE, MapleMap.dropChance(30_000, 100_000, 1, 100.0, 100.0));
    }

    @Test
    void appliesBothBuffsBeforeTruncating() {
        assertEquals(14, MapleMap.dropChance(3, 2, 2, 125.0, 95.0));
    }
}
