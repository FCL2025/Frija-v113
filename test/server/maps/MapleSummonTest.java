package server.maps;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import constants.JobConstants;

class MapleSummonTest {

    @Test
    @DisplayName("客戶端正常的攻擊速度不算外掛")
    void normalSpeed() {
        for (final int[] summon : new int[][]{{5220002, 1500}, {5211002, 1500}, {5211001, 3000}, {3121006, 3000}}) {
            final int interval = JobConstants.getSummonAttackInterval(summon[0]);
            for (int attack = 1; attack <= 100; attack++) {
                assertFalse(MapleSummon.isTooFast(attack, (attack - 1L) * summon[1], interval), summon[0] + " attack " + attack);
            }
        }
    }

    @Test
    @DisplayName("一秒一次太快")
    void tooFast() {
        assertTrue(MapleSummon.isTooFast(10, 9000, JobConstants.getSummonAttackInterval(5220002)));
        assertTrue(MapleSummon.isTooFast(10, 9000, JobConstants.getSummonAttackInterval(3121006)));
    }
}
