package handling.channel.handler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 物理傷害上限要和客戶端 CalcDamage::PDamage 的順序一致，否則正常的傷害會被當成外掛。 */
class ClientMaxDamageTest {

    @Test
    @DisplayName("defense is subtracted before the skill percentage")
    void defenseFirst() {
        // 基本 1500、殺傷力 200%、防禦 850：(1500 - 425) * 200%
        assertEquals(2150, DamageParse.clientMaxDamage(3000, 200, 850, 0), 0.001);
    }

    @Test
    @DisplayName("critical is added to the skill percentage")
    void criticalIsAdded() {
        assertEquals((1500 - 425) * 2.4, DamageParse.clientMaxDamage(1500, 100, 850, 140), 0.001);
        // 殺傷力越低，和先乘殺傷力的算法差得越多
        final double old = (1500 * 0.6 - 425) * 2.4;
        assertTrue(DamageParse.clientMaxDamage(900, 60, 850, 140) > old * 1.8);
    }
}
