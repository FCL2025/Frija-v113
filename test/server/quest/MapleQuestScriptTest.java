package server.quest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Reads wz/Quest.wz. A client may only run the quest scripts that are named there. */
class MapleQuestScriptTest {

    private static final String WZ_PATH = "net.sf.odinms.wzpath";
    private static String before;

    @BeforeAll
    static void load() {
        before = System.getProperty(WZ_PATH);
        System.setProperty(WZ_PATH, "wz");
        MapleQuest.initQuests();
    }

    @AfterAll
    static void restore() {
        if (before == null) {
            System.clearProperty(WZ_PATH);
        } else {
            System.setProperty(WZ_PATH, before);
        }
    }

    @Test
    @DisplayName("only the scripts that WZ names can be asked for")
    void scripts() {
        final MapleQuest none = MapleQuest.getInstance(4646);
        assertFalse(none.hasStartScript());
        assertFalse(none.hasEndScript());
        final MapleQuest end = MapleQuest.getInstance(4647);
        assertFalse(end.hasStartScript());
        assertTrue(end.hasEndScript());
        assertTrue(MapleQuest.getInstance(10008).hasStartScript());
        assertFalse(MapleQuest.getInstance(10008).hasEndScript());
    }

    @Test
    @DisplayName("the pet skills of 4660 and 4661 are known")
    void petSkills() {
        assertEquals(MapleQuestActionType.petskill, MapleQuestActionType.getByWZName("petskill"));
        assertEquals(MapleQuestRequirementType.petRecallLimit, MapleQuestRequirementType.getByWZName("petRecallLimit"));
        assertEquals(MapleQuestRequirementType.petAutoSpeakingLimit,
                MapleQuestRequirementType.getByWZName("petAutoSpeakingLimit"));
    }
}
