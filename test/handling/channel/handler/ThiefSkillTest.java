package handling.channel.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 盜賊技能的算式，數字來自技能說明與客戶端。 */
class ThiefSkillTest {

    @Test
    @DisplayName("vampire absorbs the 1 to 4 percent of its description")
    void vampire() {
        assertEquals(1, DamageParse.vampirePercent(1));
        assertEquals(1, DamageParse.vampirePercent(5));
        assertEquals(2, DamageParse.vampirePercent(6));
        assertEquals(3, DamageParse.vampirePercent(15));
        assertEquals(4, DamageParse.vampirePercent(16));
        assertEquals(4, DamageParse.vampirePercent(20));
    }

    @Test
    @DisplayName("assassinate accumulates up to 3, 4 and 5 times the damage")
    void assassinate() {
        assertEquals(3, DamageParse.assassinateMultiplier(6));
        assertEquals(4, DamageParse.assassinateMultiplier(9));
        assertEquals(5, DamageParse.assassinateMultiplier(12));
    }

    @Test
    @DisplayName("shadow meso costs the range of its description")
    void shadowMeso() {
        final double last = Math.nextDown(1.0);
        assertEquals(50, DamageParse.shadowMesoCost(1, 0));
        assertEquals(220, DamageParse.shadowMesoCost(1, last));
        assertEquals(340, DamageParse.shadowMesoCost(30, 0));
        assertEquals(800, DamageParse.shadowMesoCost(30, last));
    }

    @Test
    @DisplayName("meso guard blocks only what the mesos can pay")
    void mesoGuard() {
        assertEquals(500, DamageParse.mesoGuarded(1000, 78, 390));
        assertEquals(498, DamageParse.mesoGuarded(1000, 78, 389));
        assertEquals(0, DamageParse.mesoGuarded(1000, 78, 0));
        assertEquals(0, DamageParse.mesoGuarded(1, 78, 0));
        assertEquals(500_000_000, DamageParse.mesoGuarded(1_000_000_000, 90, Integer.MAX_VALUE));
    }
}
