package client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Map;

import org.apache.mina.core.future.WriteFuture;
import org.junit.jupiter.api.Test;

import constants.JobConstants;
import handling.MaplePacket;
import tools.MockIOSession;

class AranTutorialSkillsTest {
    private static final SkillEntry COMBO = new SkillEntry((byte) 1, (byte) 0, -1);

    @Test
    void playerRemovesTheLearnedEntryAndSendsTheDeletionMarker() {
        final class Session extends MockIOSession {
            byte[] last;

            @Override
            public WriteFuture write(final Object message) {
                last = ((MaplePacket) message).getBytes();
                return super.write(message);
            }
        }
        final Session session = new Session();
        final MapleCharacter player = new MapleCharacter(false);
        player.client = new MapleClient(null, null, session);
        player.job = 2000;
        player.setMap(914000100);
        final Skill combo = new Skill(20000017);
        player.changeSkillLevel(combo, (byte) 0, (byte) -1);
        player.changeSkillLevel(combo, (byte) 1, (byte) 0);
        assertEquals(1, player.getLearnedSkillLevel(combo));
        player.changeSkillLevel(combo, (byte) -1, (byte) 0);
        assertFalse(player.getSkills().containsKey(combo));
        final ByteBuffer update = ByteBuffer.wrap(session.last).order(ByteOrder.LITTLE_ENDIAN);
        assertEquals(combo.getId(), update.getInt(5));
        assertEquals(-1, update.getInt(9));
        player.setMap(140090200);
        player.changeSkillLevel_Skip(combo, (byte) 1, (byte) 1);
        assertEquals(0, player.changeSkillsLevel(Map.of(combo, COMBO)));
        assertFalse(player.getSkills().containsKey(combo));
    }

    @Test
    void portalsGiveCombosBeforeWarpAndTheyCanSurviveATutorialRelog() {
        final int[] portals = {914000200, 914000200, 914000210, 914000100, 914000100};
        for (int id = 20000014; id <= 20000018; id++) {
            final int map = portals[id - 20000014];
            final SkillEntry reset = new SkillEntry((byte) 0, (byte) -1, -1);
            assertSame(SkillEntry.REMOVED, reset.forUpdate(id, 2000, map));
            assertSame(COMBO, COMBO.forUpdate(id, 2000, map));
            assertTrue(COMBO.canKeep(id, 2000, 914000300));
            assertTrue(JobConstants.isEventSkill(id));
        }
    }

    @Test
    void staleRowsNeverBecomeLearnedSkillsAfterTheBattle() {
        for (int id = 20000014; id <= 20000018; id++) {
            assertFalse(SkillEntry.REMOVED.canKeep(id, 2000, 914000100));
            assertFalse(COMBO.canKeep(id, 2000, 914090010));
            assertFalse(COMBO.canKeep(id, 2000, 140090000));
            assertFalse(COMBO.canKeep(id, 2000, 140090200));
            assertFalse(COMBO.canKeep(id, 2112, 914000100));
            assertSame(SkillEntry.REMOVED, COMBO.forUpdate(id, 2112, 211000000));
        }
        assertTrue(COMBO.canKeep(20000013, 2000, 140090200));
        assertTrue(COMBO.canKeep(20000019, 2000, 140090200));
    }

    @Test
    void deletionIsAnUpdateOnlyAndEquipmentCanStillOverrideIt() {
        final SkillEntry removed = SkillEntry.REMOVED.forUpdate(20000014, 2000, 140090000);
        assertTrue(removed.removesSkill());
        assertEquals(-1, removed.withEquipment((byte) 0).skillevel);
        assertEquals(3, removed.withEquipment((byte) 3).skillevel);
        final SkillEntry book = new SkillEntry((byte) 0, (byte) 10, -1);
        assertSame(book, book.forUpdate(21121000, 2112, 211000000));
        assertFalse(book.removesSkill());
        // Quest 21101 sends this pair before teaching 20009000. It isn't a tutorial combo.
        final SkillEntry quest = new SkillEntry((byte) 0, (byte) -1, -1);
        assertSame(quest, quest.forUpdate(20009000, 2100, 140000000));
        assertFalse(quest.removesSkill());
    }
}
