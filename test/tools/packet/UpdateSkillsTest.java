package tools.packet;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.io.ByteArrayOutputStream;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import client.ISkill;
import client.Skill;
import client.SkillEntry;
import tools.data.output.BAOSByteOutputStream;
import tools.data.output.GenericLittleEndianWriter;

/** The bytes of the skill list in UPDATE_SKILLS, in the order the v113 client reads them. */
class UpdateSkillsTest {

    @Test
    void loginExcludesDeletionsAndStaleTutorialCombosAndKeepsMastery() {
        final Map<ISkill, SkillEntry> skills = new LinkedHashMap<>();
        skills.put(new Skill(20000014), new SkillEntry((byte) -1, (byte) 0, -1));
        skills.put(new Skill(20000018), new SkillEntry((byte) 1, (byte) 1, -1));
        skills.put(new Skill(1000), new SkillEntry((byte) 1, (byte) 0, -1));
        skills.put(new Skill(4120002), new SkillEntry((byte) 0, (byte) 10, -1));
        skills.put(new Skill(4120005), new SkillEntry((byte) -1, (byte) 0, -1));
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        PacketHelper.writeSkillInfo(new GenericLittleEndianWriter(new BAOSByteOutputStream(out)), skills, 412, 211000000);
        final String hex = "0200 E8030000 01000000 C2DD3E00 00000000 0A000000";
        assertArrayEquals(HexFormat.of().parseHex(hex.replace(" ", "")), out.toByteArray());
    }

    @Test
    void incrementalUpdateUsesNegativeOneToDeleteTheClientEntry() {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        CharacterPacket.writeSkills(new GenericLittleEndianWriter(new BAOSByteOutputStream(out)),
                Map.of(new Skill(20000014), new SkillEntry((byte) -1, (byte) 0, -1)));
        final String hex = "0100 0E2D3101 FFFFFFFF 00000000";
        assertArrayEquals(HexFormat.of().parseHex(hex.replace(" ", "")), out.toByteArray());
    }

    @Test
    @DisplayName("twelve bytes per skill and no expiration time, even for one that expires")
    void twelveBytesPerSkill() {
        final Map<ISkill, SkillEntry> skills = new LinkedHashMap<>();
        skills.put(new Skill(4120002), new SkillEntry((byte) 30, (byte) 30, -1));
        skills.put(new Skill(4120005), new SkillEntry((byte) 20, (byte) 30, 1_800_000_000_000L));

        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        CharacterPacket.writeSkills(new GenericLittleEndianWriter(new BAOSByteOutputStream(out)), skills);

        final String hex = "0200 C2DD3E00 1E000000 1E000000 C5DD3E00 14000000 1E000000";
        assertArrayEquals(HexFormat.of().parseHex(hex.replace(" ", "")), out.toByteArray(),
                () -> HexFormat.ofDelimiter(" ").formatHex(out.toByteArray()));
    }
}
