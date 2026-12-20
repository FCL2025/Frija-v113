package handling.channel.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PirateSkillTest {

    @Test
    @DisplayName("閃．連殺：第 5 下 2 倍，第 6 下 4 倍，其他技能不變")
    void barrage() {
        for (final int skill : new int[]{5121007, 15111004}) {
            final int[] expected = {1, 1, 1, 1, 2, 4};
            for (int i = 0; i < expected.length; i++) {
                assertEquals(expected[i], DamageParse.barrageMultiplier(skill, i + 1));
            }
        }
        assertEquals(1, DamageParse.barrageMultiplier(5121004, 6));
    }

    @Test
    @DisplayName("火焰噴射：每秒 10%，加上瞬‧冰火連擊的 x%，傷害超過 int 也正確")
    void burn() {
        assertEquals(1000, DamageParse.burnDamage(10000, 0));
        assertEquals(4000, DamageParse.burnDamage(10000, 30));
        assertEquals(1, DamageParse.burnDamage(5, 0));
        assertEquals(2_000_000_000_000L, DamageParse.burnDamage(20_000_000_000_000L, 0));
    }

    @Test
    @DisplayName("心靈控制：上限是客戶端公式的 4 倍")
    void mindControl() {
        assertEquals(38000, MobHandler.maxMobDamage(1000));
        assertEquals(1, MobHandler.maxMobDamage(0));
    }
}
