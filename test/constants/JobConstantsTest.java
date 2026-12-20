package constants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The pure id-range predicates out of JobConstants.
 *
 * <p>Only the functions that are arithmetic on an id are covered - the job
 * family bands and the advancement check. The delay tables are data, not
 * arithmetic, and are left alone.
 */
class JobConstantsTest {

    @Test
    @DisplayName("job family predicates")
    void jobs() {
        assertTrue(JobConstants.isAdventurer(0));
        assertTrue(JobConstants.isAdventurer(510));
        assertFalse(JobConstants.isAdventurer(1000));

        assertTrue(JobConstants.isKOC(1000));
        assertTrue(JobConstants.isKOC(1512));
        assertFalse(JobConstants.isKOC(2000));

        assertTrue(JobConstants.isAran(2000));
        assertTrue(JobConstants.isAran(2112));
        assertFalse(JobConstants.isAran(2001), "2001 is the Evan beginner, not an Aran");

        assertTrue(JobConstants.isEvan(2001));
        assertTrue(JobConstants.isEvan(2218));
        assertFalse(JobConstants.isEvan(2219));

        assertTrue(JobConstants.isResist(3000));
        assertTrue(JobConstants.isResist(3512));
        assertFalse(JobConstants.isResist(2999));
    }

    @Test
    @DisplayName("isJobFamily requires the same hundred and a forwards step")
    void jobFamily() {
        assertTrue(JobConstants.isJobFamily(100, 110));
        assertTrue(JobConstants.isJobFamily(100, 100));
        assertFalse(JobConstants.isJobFamily(110, 100), "an advancement never goes backwards");
        assertFalse(JobConstants.isJobFamily(100, 200));
    }

    @Test
    @DisplayName("damage reduction and shield guard skills of the warrior jobs")
    void warriorDefenceSkills() {
        assertEquals(1120004, JobConstants.getAchillesSkill(112));
        assertEquals(1220005, JobConstants.getAchillesSkill(122));
        assertEquals(1320005, JobConstants.getAchillesSkill(132));
        assertEquals(21120004, JobConstants.getAchillesSkill(2112));
        assertEquals(0, JobConstants.getAchillesSkill(111), "fourth job only");

        assertEquals(1120005, JobConstants.getShieldGuardSkill(112));
        assertEquals(1220006, JobConstants.getShieldGuardSkill(122));
        assertEquals(0, JobConstants.getShieldGuardSkill(132), "a dark knight has no shield skill");
    }

    @Test
    @DisplayName("element amplification only covers attack magic")
    void amplifiedMagic() {
        assertTrue(JobConstants.isAmplifiedMagic(2001005), "magic claw");
        assertTrue(JobConstants.isAmplifiedMagic(2121007), "meteor");
        assertTrue(JobConstants.isAmplifiedMagic(12111005), "flame gear");
        assertFalse(JobConstants.isAmplifiedMagic(2101002), "teleport");
        assertFalse(JobConstants.isAmplifiedMagic(2121000), "maple warrior");
        assertFalse(JobConstants.isAmplifiedMagic(2121005), "a summon");
        assertFalse(JobConstants.isAmplifiedMagic(2321008), "bishops have no amplification");
    }

    @Test
    @DisplayName("isJobLineSkill follows one advancement branch")
    void jobLineSkill() {
        assertTrue(JobConstants.isJobLineSkill(322, 3000000));
        assertTrue(JobConstants.isJobLineSkill(322, 3200000));
        assertTrue(JobConstants.isJobLineSkill(322, 3221001));
        assertFalse(JobConstants.isJobLineSkill(322, 3100000), "a marksman is not a hunter");
        assertFalse(JobConstants.isJobLineSkill(321, 3221001), "not advanced that far yet");
        assertFalse(JobConstants.isJobLineSkill(300, 3200000));
        assertFalse(JobConstants.isJobLineSkill(112, 2000000));

        assertTrue(JobConstants.isJobLineSkill(1111, 11000000));
        assertFalse(JobConstants.isJobLineSkill(1111, 11120000));
        assertTrue(JobConstants.isJobLineSkill(2112, 21000000));

        assertFalse(JobConstants.isJobLineSkill(0, 1000), "beginner skills are not part of the line");
        assertFalse(JobConstants.isJobLineSkill(1000, 10001000));
        assertFalse(JobConstants.isJobLineSkill(2000, 20001000));
    }

    @Test
    @DisplayName("each family has its own beginner job")
    void beginnerJob() {
        assertEquals(0, JobConstants.getBeginnerJob(322));
        assertEquals(0, JobConstants.getBeginnerJob(900));
        assertEquals(1000, JobConstants.getBeginnerJob(1111));
        assertEquals(2000, JobConstants.getBeginnerJob(2112));
        assertEquals(2001, JobConstants.getBeginnerJob(2218));
        assertEquals(3000, JobConstants.getBeginnerJob(3512));
    }

    @Test
    @DisplayName("event skills are told apart from ordinary beginner skills")
    void eventSkill() {
        assertTrue(JobConstants.isEventSkill(1009), "Mu Lung dojo");
        assertTrue(JobConstants.isEventSkill(10001020), "pyramid");
        assertTrue(JobConstants.isEventSkill(20001041), "low level riding");
        assertFalse(JobConstants.isEventSkill(1004), "monster riding");
        assertFalse(JobConstants.isEventSkill(1007), "maker");
        assertFalse(JobConstants.isEventSkill(12), "blessing of the fairy");
    }
}
