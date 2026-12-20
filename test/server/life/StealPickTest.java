package server.life;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 妙手術按照掉落機率抽選，稀有的道具不會和常見的一樣容易偷到。 */
class StealPickTest {

    @Test
    @DisplayName("the stolen item is weighted by its drop chance")
    void weighted() {
        final MonsterDropEntry common = new MonsterDropEntry(4000000, 900, 1, 1, (short) 0);
        final MonsterDropEntry rare = new MonsterDropEntry(2040000, 100, 1, 1, (short) 0);
        final List<MonsterDropEntry> drops = List.of(common, rare);
        assertSame(common, MapleMonster.pickByChance(drops, 0));
        assertSame(common, MapleMonster.pickByChance(drops, 0.899));
        assertSame(rare, MapleMonster.pickByChance(drops, 0.9));
        assertSame(rare, MapleMonster.pickByChance(drops, Math.nextDown(1.0)));
        assertNull(MapleMonster.pickByChance(List.of(), 0.5));
    }
}
