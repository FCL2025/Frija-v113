package client;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BattleshipTest {

    @Test
    @DisplayName("耐久度是客戶端公式 (角色等級 + 2 x 技能等級 - 120) x 200 的 10 倍")
    void sameAsClient() {
        for (int skill = 1; skill <= 10; skill++) {
            for (int level = 120; level <= 200; level++) {
                assertEquals((level + 2 * skill - 120) * 200 * 10, MapleCharacter.maxBattleshipHP(skill, level));
            }
        }
    }
}
